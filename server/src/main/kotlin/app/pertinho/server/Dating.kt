package app.pertinho.server

import app.pertinho.core.*
import java.sql.Connection
import java.sql.ResultSet
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class SearchFilters(
    val text: String = "",
    /** Chaves de interesses cujo nome traduzido combina com o texto digitado. */
    val interests: List<String> = emptyList(),
    val goal: Goal? = null,
    val minAge: Int? = null,
    val maxAge: Int? = null,
    val maxDistanceKm: Int? = null,
    val offset: Int = 0,
)

/** Uma partida vista pelos dois lados, para avisar cada pessoa com o perfil da outra. */
data class SwipeResult(val mine: Match?, val theirs: Match?)

class Dating(private val db: Database) {

    /** Perfis ainda não avaliados, com mais interesses em comum e mais perto primeiro. */
    suspend fun discover(me: UUID): List<PublicProfile> = db.tx {
        query(
            """$CANDIDATES
               AND $IN_MY_AGE_RANGE AND $IN_MY_DISTANCE
               AND NOT EXISTS (SELECT 1 FROM swipes s WHERE s.swiper_id = me.id AND s.target_id = u.id)
               ORDER BY cardinality(ARRAY(SELECT lower(unnest(u.interests)) INTERSECT SELECT lower(unnest(me.interests)))) DESC,
                        distance NULLS LAST, u.last_active_at DESC, u.id
               LIMIT 20""",
            me, null, null, null, map = ::profile,
        ).withPhotos(this)
    }

    /** Busca por nome, cidade, bio ou interesse. Inclui quem a pessoa já passou, para dar uma segunda chance. */
    suspend fun search(me: UUID, f: SearchFilters): List<PublicProfile> = db.tx {
        val like = "%" + f.text.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        query(
            """$CANDIDATES
               AND $IN_MY_AGE_RANGE AND $IN_MY_DISTANCE
               AND NOT EXISTS (SELECT 1 FROM swipes s WHERE s.swiper_id = me.id AND s.target_id = u.id AND s.action = 'LIKE')
               AND (u.name ILIKE ? OR u.city ILIKE ? OR u.bio ILIKE ?
                    OR u.interests && ? OR EXISTS (SELECT 1 FROM unnest(u.interests) i WHERE i ILIKE ?))
               AND (?::text IS NULL OR u.goal = ?)
               ORDER BY distance NULLS LAST, u.last_active_at DESC, u.id
               LIMIT 30 OFFSET ?""",
            me, f.minAge, f.maxAge, f.maxDistanceKm, like, like, like, f.interests, like, f.goal?.name, f.goal?.name, f.offset, map = ::profile,
        ).withPhotos(this)
    }

    /** Quem curtiu a pessoa e ainda espera resposta. */
    suspend fun likesMe(me: UUID): List<PublicProfile> = db.tx {
        query(
            """SELECT u.*, $DISTANCE AS distance, $AGE AS age
               FROM swipes l JOIN users u ON u.id = l.swiper_id JOIN users me ON me.id = l.target_id
               WHERE me.id = ? AND l.action = 'LIKE' AND $NOT_BLOCKED
                 AND NOT EXISTS (SELECT 1 FROM swipes s WHERE s.swiper_id = me.id AND s.target_id = u.id)
               ORDER BY l.created_at DESC LIMIT 100""",
            me, map = ::profile,
        ).withPhotos(this)
    }

    suspend fun swipe(me: UUID, target: UUID, action: SwipeAction): SwipeResult = db.tx {
        if (me == target) badRequest(Problem.OWN_PROFILE)
        val (a, b) = ordered(me, target)
        // Duas curtidas ao mesmo tempo entram em fila aqui, para a segunda enxergar a primeira.
        query("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", "$a:$b") { }

        findMatch(me, target)?.let { return@tx SwipeResult(loadMatch(me, it), null) }

        val likedMe = query(
            "SELECT 1 FROM swipes WHERE swiper_id = ? AND target_id = ? AND action = 'LIKE'", target, me,
        ) { }.isNotEmpty()
        val allowed = query(
            """SELECT 1 FROM users u, users me WHERE me.id = ? AND u.id = ? AND $NOT_BLOCKED
               AND (? OR (u.visible AND $MUTUAL_GENDER))""",
            me, target, likedMe,
        ) { }.isNotEmpty()
        if (!allowed) notFound(Problem.PROFILE_UNAVAILABLE)

        exec(
            """INSERT INTO swipes (swiper_id, target_id, action) VALUES (?, ?, ?)
               ON CONFLICT (swiper_id, target_id) DO UPDATE SET action = excluded.action, created_at = excluded.created_at""",
            me, target, action.name,
        )
        if (action != SwipeAction.LIKE || !likedMe) return@tx SwipeResult(null, null)

        val matchId = UUID.randomUUID()
        exec("INSERT INTO matches (id, user_a, user_b) VALUES (?, ?, ?)", matchId, a, b)
        SwipeResult(loadMatch(me, matchId), loadMatch(target, matchId))
    }

    /** Desfaz a última avaliação, desde que ela não tenha virado match. */
    suspend fun undo(me: UUID): PublicProfile = db.tx {
        val last = query(
            "SELECT target_id FROM swipes WHERE swiper_id = ? ORDER BY created_at DESC LIMIT 1", me,
        ) { it.getObject(1, UUID::class.java) }.firstOrNull() ?: notFound(Problem.NOTHING_TO_UNDO)
        if (findMatch(me, last) != null) conflict(Problem.ALREADY_MATCHED)
        exec("DELETE FROM swipes WHERE swiper_id = ? AND target_id = ?", me, last)
        loadProfile(me, last)
    }

    suspend fun matches(me: UUID): List<Match> = db.tx {
        query("SELECT id FROM matches WHERE user_a = ? OR user_b = ?", me, me) { it.getObject(1, UUID::class.java) }
            .map { loadMatch(me, it) }
            .sortedByDescending { it.lastMessage?.createdAt ?: it.createdAt }
    }

    /** Desfaz o match e devolve a outra pessoa. Vale como um bloqueio: os dois não se veem mais. */
    suspend fun unmatch(me: UUID, matchId: UUID): UUID = db.tx {
        otherPerson(me, matchId).also { blockIn(me, it) }
    }

    suspend fun messages(me: UUID, matchId: UUID, before: Long?): List<Message> = db.tx {
        otherPerson(me, matchId)
        query(
            "SELECT * FROM messages WHERE match_id = ? AND id < ? ORDER BY id DESC LIMIT 50",
            matchId, before ?: Long.MAX_VALUE, map = ::message,
        ).reversed()
    }

    suspend fun markRead(me: UUID, matchId: UUID) {
        db.tx {
            otherPerson(me, matchId)
            exec("UPDATE messages SET read_at = now() WHERE match_id = ? AND sender_id <> ? AND read_at IS NULL", matchId, me)
        }
    }

    suspend fun send(me: UUID, matchId: UUID, text: String): Pair<Message, UUID> {
        Rules.messageError(text)?.let(::badRequest)
        return db.tx {
            val other = otherPerson(me, matchId)
            query(
                "INSERT INTO messages (match_id, sender_id, text) VALUES (?, ?, ?) RETURNING *",
                matchId, me, text.trim(), map = ::message,
            ).first() to other
        }
    }

    /** Confirma o match e devolve quem está do outro lado. */
    suspend fun partner(me: UUID, matchId: UUID): UUID = db.tx { otherPerson(me, matchId) }

    /** Bloqueia e devolve o id do match desfeito, se havia um. */
    suspend fun block(me: UUID, target: UUID): UUID? = db.tx { blockIn(me, target) }

    suspend fun report(me: UUID, target: UUID, r: ReportRequest): UUID? = db.tx {
        if (me == target) badRequest(Problem.OWN_PROFILE)
        requireUser(target)
        exec(
            "INSERT INTO reports (reporter_id, reported_id, reason, details) VALUES (?, ?, ?, ?)",
            me, target, r.reason.name, r.details.take(1000),
        )
        blockIn(me, target)
    }

    /** Pares (outra pessoa, match) de alguém, usados para avisar quando a conta é apagada. */
    suspend fun matchPartners(me: UUID): List<Pair<UUID, UUID>> = db.tx {
        query("SELECT id, CASE WHEN user_a = ? THEN user_b ELSE user_a END FROM matches WHERE user_a = ? OR user_b = ?", me, me, me) {
            it.getObject(2, UUID::class.java) to it.getObject(1, UUID::class.java)
        }
    }

    private fun Connection.blockIn(me: UUID, target: UUID): UUID? {
        if (me == target) badRequest(Problem.OWN_PROFILE)
        requireUser(target)
        exec("INSERT INTO blocks VALUES (?, ?) ON CONFLICT DO NOTHING", me, target)
        exec(
            "DELETE FROM swipes WHERE (swiper_id = ? AND target_id = ?) OR (swiper_id = ? AND target_id = ?)",
            me, target, target, me,
        )
        val match = findMatch(me, target)
        if (match != null) exec("DELETE FROM matches WHERE id = ?", match)
        return match
    }

    private fun Connection.requireUser(id: UUID) {
        if (query("SELECT 1 FROM users WHERE id = ?", id) { }.isEmpty()) notFound(Problem.PROFILE_UNAVAILABLE)
    }

    private fun Connection.findMatch(x: UUID, y: UUID): UUID? {
        val (a, b) = ordered(x, y)
        return query("SELECT id FROM matches WHERE user_a = ? AND user_b = ?", a, b) {
            it.getObject(1, UUID::class.java)
        }.firstOrNull()
    }

    /** Confirma que a pessoa faz parte do match e devolve quem está do outro lado. */
    private fun Connection.otherPerson(me: UUID, matchId: UUID): UUID = query(
        "SELECT CASE WHEN user_a = ? THEN user_b ELSE user_a END FROM matches WHERE id = ? AND (user_a = ? OR user_b = ?)",
        me, matchId, me, me,
    ) { it.getObject(1, UUID::class.java) }.firstOrNull() ?: notFound(Problem.MATCH_GONE)

    private fun Connection.loadMatch(me: UUID, id: UUID): Match {
        val other = otherPerson(me, id)
        return query(
            """SELECT created_at, (SELECT count(*) FROM messages
                 WHERE match_id = m.id AND sender_id <> ? AND read_at IS NULL) AS unread FROM matches m WHERE id = ?""",
            me, id,
        ) {
            Match(
                id = id.toString(),
                profile = loadProfile(me, other),
                createdAt = it.getTimestamp("created_at").time,
                lastMessage = query("SELECT * FROM messages WHERE match_id = ? ORDER BY id DESC LIMIT 1", id, map = ::message)
                    .firstOrNull(),
                unread = it.getInt("unread"),
            )
        }.first()
    }

    private fun Connection.loadProfile(me: UUID, id: UUID): PublicProfile = query(
        "SELECT u.*, $DISTANCE AS distance, $AGE AS age FROM users u, users me WHERE me.id = ? AND u.id = ?",
        me, id, map = ::profile,
    ).withPhotos(this).firstOrNull() ?: notFound()

    private fun List<PublicProfile>.withPhotos(c: Connection): List<PublicProfile> {
        if (isEmpty()) return this
        val byUser = c.query(
            "SELECT user_id, id FROM photos WHERE user_id::text = ANY (?) ORDER BY position", map { it.id },
        ) { it.getString(1) to photo(it.getString(2)) }.groupBy({ it.first }, { it.second })
        return map { it.copy(photos = byUser[it.id].orEmpty()) }
    }

    private companion object {
        /** A mesma ordem que o Postgres usa para uuid (a de java.util.UUID é com sinal). */
        fun ordered(x: UUID, y: UUID) = if (x.toString() < y.toString()) x to y else y to x

        const val AGE = "date_part('year', age(u.birth_date))::int"
        const val DISTANCE = "distance_km(me.latitude, me.longitude, u.latitude, u.longitude)"
        const val NOT_BLOCKED = """NOT EXISTS (SELECT 1 FROM blocks b WHERE
            (b.blocker_id = me.id AND b.blocked_id = u.id) OR (b.blocker_id = u.id AND b.blocked_id = me.id))"""
        const val MUTUAL_GENDER = "u.gender = ANY (me.interested_in) AND me.gender = ANY (u.interested_in)"
        const val IN_MY_AGE_RANGE = "$AGE BETWEEN coalesce(f.min_age, me.min_age) AND coalesce(f.max_age, me.max_age)"

        // Quem não informou a localização aparece para todos, sem distância.
        const val IN_MY_DISTANCE = "coalesce($DISTANCE <= coalesce(f.max_km, me.max_distance_km), true)"

        /** Pessoas visíveis que combinam nos dois sentidos. Parâmetros: eu, idade mínima, idade máxima, distância. */
        const val CANDIDATES = """SELECT u.*, $DISTANCE AS distance, $AGE AS age
            FROM users me
            JOIN users u ON u.id <> me.id AND u.visible
            CROSS JOIN (SELECT ?::uuid AS me, ?::int AS min_age, ?::int AS max_age, ?::int AS max_km) f
            WHERE me.id = f.me AND $MUTUAL_GENDER AND $NOT_BLOCKED
              AND date_part('year', age(me.birth_date)) BETWEEN u.min_age AND u.max_age"""

        fun profile(rs: ResultSet) = PublicProfile(
            id = rs.getString("id"),
            name = rs.getString("name"),
            age = rs.getInt("age"),
            gender = Gender.valueOf(rs.getString("gender")),
            goal = rs.getString("goal")?.let(Goal::valueOf),
            bio = rs.getString("bio"),
            city = rs.getString("city"),
            interests = rs.strings("interests"),
            distanceKm = (rs.getObject("distance") as Double?)?.let { max(1, it.roundToInt()) },
            photos = emptyList(),
        )

        fun message(rs: ResultSet) = Message(
            id = rs.getLong("id"),
            matchId = rs.getString("match_id"),
            senderId = rs.getString("sender_id"),
            text = rs.getString("text"),
            createdAt = rs.getTimestamp("created_at").time,
        )
    }
}
