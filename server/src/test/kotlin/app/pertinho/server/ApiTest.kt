package app.pertinho.server

import app.pertinho.core.*
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.KotlinxWebsocketSerializationConverter
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.sql.DriverManager
import java.time.LocalDate
import java.util.UUID
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.*

class ApiTest {
    private val url = System.getenv("TEST_DB_URL") ?: "jdbc:postgresql://localhost:5433/postgres"
    private val dir = createTempDirectory("fotos").toFile()
    private lateinit var db: Database
    private lateinit var http: HttpClient

    @BeforeTest fun setUp() {
        DriverManager.getConnection(url, "postgres", "postgres").use {
            it.createStatement().execute("DROP SCHEMA public CASCADE; CREATE SCHEMA public")
        }
        db = Database(url, "postgres", "postgres")
    }

    @AfterTest fun tearDown() {
        db.close()
        dir.deleteRecursively()
    }

    private fun api(demo: Boolean = false, authPerMinute: Int = 1000, block: suspend ApplicationTestBuilder.() -> Unit) =
        testApplication {
            val photos = PhotoStore(dir)
            val demoData = if (demo) Demo(db, photos).also { it.seed() } else null
            application { pertinho(db, photos, demoData, Turn("segredo", "", 3478), authPerMinute) }
            http = createClient {
                install(ContentNegotiation) { json() }
                install(WebSockets) { contentConverter = KotlinxWebsocketSerializationConverter(Json) }
            }
            block()
        }

    private inner class Person(val token: String, val profile: MyProfile) {
        val id get() = profile.id
        suspend fun call(method: HttpMethod, path: String, body: Any? = null): HttpResponse = http.request(path) {
            this.method = method
            bearerAuth(token)
            if (body != null) { contentType(ContentType.Application.Json); setBody(body) }
        }
        suspend fun get(path: String) = call(HttpMethod.Get, path)
        suspend fun post(path: String, body: Any? = null) = call(HttpMethod.Post, path, body)
        suspend fun like(other: Person): Match? =
            post("/swipes", SwipeRequest(other.id, SwipeAction.LIKE)).body<SwipeResponse>().match
        suspend fun pass(other: Person) = post("/swipes", SwipeRequest(other.id, SwipeAction.PASS))
        suspend fun discover() = get("/discover").body<List<PublicProfile>>().map { it.name }
        suspend fun search(query: String) = get("/search?$query").body<List<PublicProfile>>().map { it.name }
        suspend fun at(lat: Double, lon: Double) = apply {
            assertEquals(HttpStatusCode.NoContent, call(HttpMethod.Put, "/me/location", LocationRequest(lat, lon)).status)
        }
        suspend fun edit(change: UpdateProfileRequest.() -> UpdateProfileRequest): HttpResponse = with(profile) {
            call(HttpMethod.Put, "/me", UpdateProfileRequest(name, gender, interestedIn, goal, bio, city, interests, minAge, maxAge, maxDistanceKm, visible).change())
        }
    }

    private fun request(name: String, gender: Gender, wants: Set<Gender>, age: Int = 30) = RegisterRequest(
        "$name@exemplo.com", "senha-boa", name, LocalDate.now().minusYears(age.toLong()).toString(), gender, wants,
    )

    private suspend fun signUp(body: RegisterRequest) =
        http.post("/auth/register") { contentType(ContentType.Application.Json); setBody(body) }

    private suspend fun person(name: String, gender: Gender, wants: Gender, age: Int = 30): Person {
        val r = signUp(request(name, gender, setOf(wants), age))
        assertEquals(HttpStatusCode.Created, r.status, r.bodyAsText())
        return r.body<AuthResponse>().let { Person(it.token, it.profile) }
    }

    private suspend fun ana() = person("Ana", Gender.WOMAN, Gender.MAN)
    private suspend fun beto() = person("Beto", Gender.MAN, Gender.WOMAN)

    private suspend fun login(email: String, password: String) =
        http.post("/auth/login") { contentType(ContentType.Application.Json); setBody(LoginRequest(email, password)) }

    @Test fun `cadastro login e logout`() = api {
        val ana = ana()
        assertEquals(30, ana.profile.age)
        assertEquals(HttpStatusCode.Conflict, signUp(request("ANA", Gender.WOMAN, setOf(Gender.MAN))).status)
        val minor = request("Jovem", Gender.MAN, setOf(Gender.WOMAN))
            .copy(birthDate = LocalDate.now().minusYears(18).plusDays(1).toString())
        assertEquals(HttpStatusCode.BadRequest, signUp(minor).status)

        assertEquals(HttpStatusCode.OK, login(" Ana@Exemplo.com ", "senha-boa").status)
        for (bad in listOf(login("ana@exemplo.com", "errada123"), login("nao@existe.com", "senha-boa"))) {
            assertEquals(HttpStatusCode.Unauthorized, bad.status)
            assertEquals(Problem.WRONG_CREDENTIALS, bad.body<ApiError>().code)
        }
        assertEquals(HttpStatusCode.Unauthorized, http.get("/me").status)
        ana.post("/auth/logout")
        assertEquals(HttpStatusCode.Unauthorized, ana.get("/me").status)
        assertEquals(HttpStatusCode.BadRequest, http.post("/auth/login") {
            contentType(ContentType.Application.Json); setBody("{")
        }.status)
    }

    @Test fun `limita tentativas de login`() = api(authPerMinute = 2) {
        repeat(2) { assertEquals(HttpStatusCode.Unauthorized, login("a@b.com", "x").status) }
        val blocked = login("a@b.com", "x")
        assertEquals(HttpStatusCode.TooManyRequests, blocked.status)
        assertEquals(Problem.TOO_MANY_ATTEMPTS, blocked.body<ApiError>().code)
    }

    @Test fun `descobrir respeita genero idade distancia e visibilidade`() = api {
        val ana = ana().at(-23.55, -46.63) // São Paulo
        beto().at(-23.56, -46.65)
        person("Carlos", Gender.MAN, Gender.MAN)                 // não procura mulheres
        person("Duda", Gender.WOMAN, Gender.WOMAN)               // Ana não procura mulheres
        person("Edu", Gender.MAN, Gender.WOMAN).at(-22.9, -43.2) // Rio, ~360 km
        person("Gil", Gender.MAN, Gender.WOMAN)                  // sem localização
        person("Hugo", Gender.MAN, Gender.WOMAN).edit { copy(visible = false) }
        person("Ivo", Gender.MAN, Gender.WOMAN).edit { copy(minAge = 40, maxAge = 50) }
        person("Jo", Gender.MAN, Gender.WOMAN, age = 60)
        ana.edit { copy(maxAge = 45) }

        assertEquals(listOf("Beto", "Gil"), ana.discover())
        assertEquals(listOf("Beto", "Edu", "Gil"), ana.search("maxDistanceKm=400"))
        assertEquals(setOf("Gil", "Jo"), ana.search("maxAge=70&maxDistanceKm=1").toSet() - "Beto")
        val raw = ana.get("/discover").bodyAsText()
        for (secret in listOf("latitude", "email", "birthDate", "exemplo.com")) assertFalse(secret in raw, secret)
    }

    @Test fun `busca por texto`() = api {
        val ana = ana()
        beto().edit { copy(interests = listOf("hiking", "Xadrez"), goal = Goal.SERIOUS, city = "Recife") }
        person("Caio", Gender.MAN, Gender.WOMAN).edit { copy(bio = "100% cinéfilo") }
        assertEquals(listOf("Beto"), ana.search("q=xad"))
        assertEquals(listOf("Beto"), ana.search("q=trilhas&interest=hiking"))
        assertEquals(listOf("Beto"), ana.search("goal=SERIOUS"))
        assertEquals(emptyList(), ana.search("goal=CASUAL"))
        assertEquals(Goal.SERIOUS, ana.get("/discover").body<List<PublicProfile>>().first { it.name == "Beto" }.goal)
        assertEquals(listOf("Beto"), ana.search("q=RECIFE"))
        assertEquals(listOf("Caio"), ana.search("q=%25"))
        assertEquals(emptyList(), ana.search("q=_"))
    }

    @Test fun `passar desfazer e curtir`() = api {
        val (ana, beto) = ana() to beto()
        ana.pass(beto)
        assertEquals(emptyList(), ana.discover())
        assertEquals(listOf("Beto"), ana.search("q="))
        assertEquals("Beto", ana.post("/swipes/undo").body<UndoResponse>().profile.name)
        assertEquals(listOf("Beto"), ana.discover())
        assertEquals(HttpStatusCode.NotFound, ana.post("/swipes/undo").status)

        assertNull(ana.like(beto))
        assertEquals(listOf("Ana"), beto.get("/likes").body<List<PublicProfile>>().map { it.name })
        assertEquals("Ana", assertNotNull(beto.like(ana)).profile.name)
        assertEquals(emptyList(), beto.get("/likes").body<List<PublicProfile>>())
        assertEquals(HttpStatusCode.Conflict, beto.post("/swipes/undo").status)
        assertEquals(1, ana.get("/matches").body<List<Match>>().size)
    }

    @Test fun `curtidas simultaneas sempre viram match`() = api {
        val ana = ana()
        repeat(15) { i ->
            val other = person("P$i", Gender.MAN, Gender.WOMAN)
            val results = coroutineScope {
                listOf(async { ana.like(other) }, async { other.like(ana) }).awaitAll()
            }
            assertTrue(results.any { it != null }, "rodada $i")
        }
        assertEquals(15, ana.get("/matches").body<List<Match>>().size)
    }

    @Test fun `chat em tempo real e so para quem deu match`() = api {
        val (ana, beto) = ana() to beto()
        val intruder = person("Caio", Gender.MAN, Gender.WOMAN)
        http.webSocket("/ws", { bearerAuth(beto.token) }) {
            // Uma ida e volta garante que o servidor já registrou a conexão.
            beto.like(ana)
            kotlinx.coroutines.delay(200)
            val match = assertNotNull(ana.like(beto))
            assertEquals(match.id, withTimeout(3000) { receiveDeserialized<LiveEvent>() }.newMatch?.id)

            val path = "/matches/${match.id}/messages"
            assertEquals(HttpStatusCode.Created, ana.post(path, SendMessageRequest(" oi! ")).status)
            assertEquals("oi!", withTimeout(3000) { receiveDeserialized<LiveEvent>() }.message?.text)
            assertEquals(1, beto.get("/matches").body<List<Match>>().single().unread)
            beto.post("/matches/${match.id}/read")
            assertEquals(0, beto.get("/matches").body<List<Match>>().single().unread)

            assertEquals(HttpStatusCode.BadRequest, ana.post(path, SendMessageRequest("  ")).status)
            assertEquals(HttpStatusCode.NotFound, intruder.get(path).status)
            assertEquals(HttpStatusCode.NotFound, intruder.post(path, SendMessageRequest("oi")).status)
            assertEquals(HttpStatusCode.NotFound, intruder.call(HttpMethod.Delete, "/matches/${match.id}").status)

            ana.call(HttpMethod.Delete, "/matches/${match.id}")
            assertEquals(match.id, withTimeout(3000) { receiveDeserialized<LiveEvent>() }.matchRemoved)
            assertEquals(HttpStatusCode.NotFound, beto.post(path, SendMessageRequest("volta")).status)
            assertEquals(emptyList(), beto.search("q="))
        }
    }

    @Test fun `chamada so entre quem deu match e esta conectado`() = api {
        val (ana, beto) = ana() to beto()
        val intruder = person("Caio", Gender.MAN, Gender.WOMAN)
        beto.like(ana)
        val path = "/matches/${ana.like(beto)!!.id}/call"
        val invite = CallSignal("c1", CallStep.INVITE, video = true)
        val offline = ana.post(path, invite)
        assertEquals(HttpStatusCode.Conflict to Problem.NOT_ONLINE, offline.status to offline.body<ApiError>().code)
        http.webSocket("/ws", { bearerAuth(beto.token) }) {
            kotlinx.coroutines.delay(200)
            assertEquals(HttpStatusCode.NotFound, intruder.post(path, invite).status)
            assertEquals(HttpStatusCode.NoContent, ana.post(path, invite).status)
            val event = assertNotNull(withTimeout(3000) { receiveDeserialized<LiveEvent>() }.call)
            assertEquals(ana.id to invite, event.fromUserId to event.signal)
            beto.post(path, CallSignal("c1", CallStep.ACCEPT))
            assertEquals(beto.id, withTimeout(3000) { receiveDeserialized<LiveEvent>() }.call?.fromUserId)
        }
        val config = ana.get("/calls/config").body<CallConfig>()
        assertEquals("turn:localhost:3478?transport=udp", config.urls.first())
        assertTrue(config.username.endsWith(ana.id))
    }

    @Test fun `mensagens antigas vem em paginas`() = api {
        val (ana, beto) = ana() to beto()
        beto.like(ana)
        val path = "/matches/${ana.like(beto)!!.id}/messages"
        repeat(60) { ana.post(path, SendMessageRequest("m$it")) }
        val recent = beto.get(path).body<List<Message>>()
        assertEquals("m10" to "m59", recent.first().text to recent.last().text)
        assertEquals(10, beto.get("$path?before=${recent.first().id}").body<List<Message>>().size)
    }

    @Test fun `bloquear e denunciar somem com a pessoa`() = api {
        val (ana, beto) = ana() to beto()
        beto.like(ana); ana.like(beto)
        val r = ana.post("/users/${beto.id}/report", ReportRequest(ReportReason.SPAM, "link suspeito"))
        assertEquals(HttpStatusCode.NoContent, r.status)
        for (p in listOf(ana, beto)) {
            assertEquals(emptyList(), p.get("/matches").body<List<Match>>())
            assertEquals(emptyList(), p.search("q="))
        }
        assertEquals(HttpStatusCode.NotFound, beto.post("/swipes", SwipeRequest(ana.id, SwipeAction.LIKE)).status)
        assertEquals(HttpStatusCode.NotFound, ana.post("/users/${UUID.randomUUID()}/block").status)
    }

    @Test fun fotos() = api {
        val (ana, beto) = ana() to beto()
        suspend fun upload(bytes: ByteArray) = http.post("/me/photos") { bearerAuth(ana.token); setBody(bytes) }
        val png = ByteArrayOutputStream().also {
            ImageIO.write(BufferedImage(3000, 1500, BufferedImage.TYPE_INT_ARGB), "png", it)
        }.toByteArray()

        assertEquals(HttpStatusCode.BadRequest, upload("<html>".toByteArray()).status)
        assertEquals(HttpStatusCode.PayloadTooLarge, upload(ByteArray(Rules.MAX_PHOTO_BYTES + 1)).status)
        val photos = (1..Rules.MAX_PHOTOS).map { upload(png).body<MyProfile>() }.last().photos
        assertEquals(HttpStatusCode.Conflict, upload(png).status)
        assertEquals(Rules.MAX_PHOTOS, dir.list()!!.size)

        val saved = ImageIO.read(http.get(photos[0].path).bodyAsBytes().inputStream())
        assertEquals(1440 to 720, saved.width to saved.height)
        assertEquals(HttpStatusCode.NotFound, http.get("/photos/..%2F..%2Fetc%2Fpasswd").status)

        assertEquals(HttpStatusCode.NotFound, beto.call(HttpMethod.Delete, "/me/photos/${photos[0].id}").status)
        assertEquals(photos[3].id, ana.post("/me/photos/${photos[3].id}/main").body<MyProfile>().photos[0].id)
        ana.call(HttpMethod.Delete, "/me/photos/${photos[3].id}")
        assertEquals(HttpStatusCode.NotFound, http.get(photos[3].path).status)
        assertEquals(5, beto.get("/discover").body<List<PublicProfile>>().single().photos.size)
    }

    @Test fun `apagar a conta remove tudo`() = api {
        val (ana, beto) = ana() to beto()
        beto.like(ana); ana.like(beto)
        assertEquals(HttpStatusCode.Forbidden, ana.post("/me/delete", DeleteAccountRequest("errada")).status)
        assertEquals(HttpStatusCode.NoContent, ana.post("/me/delete", DeleteAccountRequest("senha-boa")).status)
        assertEquals(HttpStatusCode.Unauthorized, ana.get("/me").status)
        assertEquals(emptyList(), beto.get("/matches").body<List<Match>>())
    }

    @Test fun `validacao do perfil e da localizacao`() = api {
        val ana = ana()
        assertEquals(HttpStatusCode.BadRequest, ana.edit { copy(minAge = 17) }.status)
        assertEquals(HttpStatusCode.BadRequest, ana.edit { copy(bio = "x".repeat(501)) }.status)
        assertEquals(HttpStatusCode.BadRequest, ana.edit { copy(interestedIn = emptySet()) }.status)
        assertEquals(HttpStatusCode.BadRequest, ana.call(HttpMethod.Put, "/me/location", LocationRequest(91.0, 0.0)).status)
    }

    @Test fun `perfis de demonstracao`() = api(demo = true) {
        val ana = ana()
        assertEquals(4, ana.discover().size)
        assertTrue(ana.get("/likes").body<List<PublicProfile>>().all { it.photos.size == 1 })
        assertEquals(2, ana.get("/likes").body<List<PublicProfile>>().size)
        assertEquals(HttpStatusCode.Unauthorized, login("demo0@demo.pertinho.invalid", "!").status)
    }
}
