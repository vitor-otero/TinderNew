package app.pertinho.server

import app.pertinho.core.*
import at.favre.lib.crypto.bcrypt.BCrypt
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.sql.Connection
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeParseException
import java.util.Base64
import java.util.UUID
import kotlin.math.round

class Accounts(private val db: Database, private val photos: PhotoStore) {
    private val random = SecureRandom()
    private val decoyHash = hash("senha-que-ninguem-usa")

    suspend fun register(r: RegisterRequest): AuthResponse {
        val email = r.email.trim().lowercase()
        (Rules.emailError(email) ?: Rules.passwordError(r.password) ?: Rules.nameError(r.name))?.let(::badRequest)
        if (r.interestedIn.isEmpty()) badRequest("Escolha quem você quer conhecer.")
        val birth = try {
            LocalDate.parse(r.birthDate)
        } catch (_: DateTimeParseException) {
            badRequest("Data de nascimento inválida.")
        }
        val age = Period.between(birth, LocalDate.now()).years
        if (age < Rules.MIN_AGE) badRequest("É preciso ter ${Rules.MIN_AGE} anos ou mais.")
        if (age > 120) badRequest("Data de nascimento inválida.")

        val passwordHash = withContext(Dispatchers.Default) { hash(r.password) }
        val id = UUID.randomUUID()
        return db.tx {
            val created = exec(
                """INSERT INTO users (id, email, password_hash, name, birth_date, gender, interested_in)
                   VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT (email) DO NOTHING""",
                id, email, passwordHash, r.name.trim(), birth, r.gender.name, r.interestedIn.map { it.name },
            )
            if (created == 0) conflict("Já existe uma conta com esse e-mail.")
            AuthResponse(newSession(id), loadMe(id))
        }
    }

    suspend fun login(r: LoginRequest): AuthResponse {
        val found = db.tx {
            query("SELECT id, password_hash FROM users WHERE email = ?", r.email.trim().lowercase()) {
                it.getObject("id", UUID::class.java) to it.getString("password_hash")
            }.firstOrNull()
        }
        // Compara sempre, para o tempo de resposta não revelar se o e-mail existe.
        val ok = verify(r.password, found?.second ?: decoyHash)
        if (found == null || !ok) throw ApiException(HttpStatusCode.Unauthorized, "E-mail ou senha incorretos.")
        return db.tx {
            exec("DELETE FROM sessions WHERE user_id = ? AND expires_at < now()", found.first)
            AuthResponse(newSession(found.first), loadMe(found.first))
        }
    }

    suspend fun authenticate(token: String): UUID? = db.tx {
        query(
            """UPDATE users SET last_active_at = now()
               WHERE id = (SELECT user_id FROM sessions WHERE token_hash = ? AND expires_at > now())
               RETURNING id""",
            sha256(token),
        ) { it.getObject(1, UUID::class.java) }.firstOrNull()
    }

    suspend fun logout(token: String) {
        db.tx { exec("DELETE FROM sessions WHERE token_hash = ?", sha256(token)) }
    }

    suspend fun me(id: UUID): MyProfile = db.tx { loadMe(id) }

    suspend fun update(id: UUID, r: UpdateProfileRequest): MyProfile {
        val clean = r.copy(
            name = r.name.trim(), bio = r.bio.trim(), city = r.city.trim(),
            interests = r.interests.map { it.trim() }.distinctBy { it.lowercase() },
        )
        Rules.profileError(clean)?.let(::badRequest)
        return db.tx {
            exec(
                """UPDATE users SET name = ?, gender = ?, interested_in = ?, bio = ?, city = ?, interests = ?,
                   min_age = ?, max_age = ?, max_distance_km = ?, visible = ? WHERE id = ?""",
                clean.name, clean.gender.name, clean.interestedIn.map { it.name }, clean.bio, clean.city,
                clean.interests, clean.minAge, clean.maxAge, clean.maxDistanceKm, clean.visible, id,
            )
            loadMe(id)
        }
    }

    suspend fun setLocation(id: UUID, r: LocationRequest) {
        if (r.latitude !in -90.0..90.0 || r.longitude !in -180.0..180.0) badRequest("Localização inválida.")
        db.tx {
            exec("UPDATE users SET latitude = ?, longitude = ? WHERE id = ?", coarse(r.latitude), coarse(r.longitude), id)
        }
    }

    suspend fun addPhoto(id: UUID, bytes: ByteArray): MyProfile {
        val photoId = photos.save(bytes)
        try {
            return db.tx {
                query("SELECT id FROM users WHERE id = ? FOR UPDATE", id) { }
                val count = query("SELECT count(*) FROM photos WHERE user_id = ?", id) { it.getInt(1) }.first()
                if (count >= Rules.MAX_PHOTOS) conflict("Você já tem ${Rules.MAX_PHOTOS} fotos.")
                exec(
                    """INSERT INTO photos (id, user_id, position)
                       SELECT ?, ?, coalesce(max(position), 0) + 1 FROM photos WHERE user_id = ?""",
                    photoId, id, id,
                )
                loadMe(id)
            }
        } catch (e: Throwable) {
            photos.delete(photoId)
            throw e
        }
    }

    suspend fun makeMainPhoto(id: UUID, photoId: UUID): MyProfile = db.tx {
        val changed = exec(
            """UPDATE photos SET position = (SELECT min(position) - 1 FROM photos WHERE user_id = ?)
               WHERE id = ? AND user_id = ?""",
            id, photoId, id,
        )
        if (changed == 0) notFound("Foto não encontrada.")
        loadMe(id)
    }

    suspend fun deletePhoto(id: UUID, photoId: UUID): MyProfile {
        val profile = db.tx {
            if (exec("DELETE FROM photos WHERE id = ? AND user_id = ?", photoId, id) == 0) notFound("Foto não encontrada.")
            loadMe(id)
        }
        photos.delete(photoId)
        return profile
    }

    suspend fun delete(id: UUID, password: String) {
        val hash = db.tx { query("SELECT password_hash FROM users WHERE id = ?", id) { it.getString(1) }.first() }
        if (!verify(password, hash)) throw ApiException(HttpStatusCode.Forbidden, "Senha incorreta.")
        val files = db.tx {
            val ids = query("SELECT id FROM photos WHERE user_id = ?", id) { it.getObject(1, UUID::class.java) }
            exec("DELETE FROM users WHERE id = ?", id)
            ids
        }
        files.forEach { photos.delete(it) }
    }

    private fun Connection.newSession(userId: UUID): String {
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
        exec("INSERT INTO sessions VALUES (?, ?, now() + interval '90 days')", sha256(token), userId)
        return token
    }

    private fun Connection.loadMe(id: UUID): MyProfile = query(
        "SELECT *, date_part('year', age(birth_date))::int AS age FROM users WHERE id = ?", id,
    ) {
        MyProfile(
            id = id.toString(),
            email = it.getString("email"),
            name = it.getString("name"),
            birthDate = it.getString("birth_date"),
            age = it.getInt("age"),
            gender = Gender.valueOf(it.getString("gender")),
            interestedIn = it.strings("interested_in").map(Gender::valueOf).toSet(),
            bio = it.getString("bio"),
            city = it.getString("city"),
            interests = it.strings("interests"),
            minAge = it.getInt("min_age"),
            maxAge = it.getInt("max_age"),
            maxDistanceKm = it.getInt("max_distance_km"),
            visible = it.getBoolean("visible"),
            hasLocation = it.getObject("latitude") != null,
            photos = photosOf(id),
        )
    }.firstOrNull() ?: notFound()

    private suspend fun verify(password: String, hash: String): Boolean = withContext(Dispatchers.Default) {
        password.encodeToByteArray().size <= Rules.MAX_PASSWORD_BYTES &&
            BCrypt.verifyer().verify(password.toCharArray(), hash).verified
    }

    private fun coarse(value: Double) = round(value * 100) / 100
}

fun hash(password: String): String = BCrypt.withDefaults().hashToString(12, password.toCharArray())

private fun sha256(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

fun Connection.photosOf(userId: UUID): List<Photo> =
    query("SELECT id FROM photos WHERE user_id = ? ORDER BY position", userId) { photo(it.getString(1)) }

fun photo(id: String) = Photo(id, "/photos/$id.jpg")
