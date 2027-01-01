package app.pertinho.server

import app.pertinho.core.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.KotlinxWebsocketSerializationConverter
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.*
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.runBlocking
import kotlinx.io.readByteArray
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

fun main() {
    fun env(name: String, default: String) = System.getenv(name)?.takeIf { it.isNotBlank() } ?: default

    val db = Database(
        url = env("DB_URL", "jdbc:postgresql://localhost:5432/pertinho"),
        user = env("DB_USER", "pertinho"),
        password = env("DB_PASSWORD", "pertinho"),
    )
    val photos = PhotoStore(File(env("UPLOAD_DIR", "uploads")))
    val demo = if (env("SEED_DEMO", "false").toBoolean()) Demo(db, photos).also { runBlocking { it.seed() } } else null

    val turn = System.getenv("TURN_SECRET")?.takeIf { it.isNotBlank() }
        ?.let { Turn(it, env("TURN_HOST", ""), env("TURN_PORT", "3478").toInt()) }

    embeddedServer(CIO, port = env("PORT", "8080").toInt(), host = "0.0.0.0") { pertinho(db, photos, demo, turn) }
        .start(wait = true)
}

private val AuthLimit = RateLimitName("auth")

fun Application.pertinho(db: Database, photos: PhotoStore, demo: Demo? = null, turn: Turn? = null, authPerMinute: Int = 30) {
    val accounts = Accounts(db, photos)
    val dating = Dating(db)
    val hub = LiveHub()
    val json = Json { ignoreUnknownKeys = true }

    install(CallLogging)
    install(ContentNegotiation) { json(json) }
    install(WebSockets) {
        pingPeriod = 20.seconds
        timeout = 40.seconds
        maxFrameSize = 64 * 1024
        contentConverter = KotlinxWebsocketSerializationConverter(json)
    }
    install(RateLimit) {
        register(AuthLimit) {
            rateLimiter(limit = authPerMinute, refillPeriod = 1.minutes)
            requestKey { it.request.origin.remoteHost }
        }
    }
    install(StatusPages) {
        exception<ApiException> { call, e -> call.respond(e.status, ApiError(e.problem)) }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ApiError(Problem.INVALID_REQUEST))
        }
        exception<Throwable> { call, e ->
            call.application.environment.log.error("Erro em ${call.request.path()}", e)
            call.respond(HttpStatusCode.InternalServerError, ApiError(Problem.UNKNOWN))
        }
        status(HttpStatusCode.TooManyRequests) { call, status ->
            call.respond(status, ApiError(Problem.TOO_MANY_ATTEMPTS))
        }
        status(HttpStatusCode.Unauthorized) { call, status ->
            call.respond(status, ApiError(Problem.SIGNED_OUT))
        }
    }
    install(Authentication) {
        bearer { authenticate { credential -> accounts.authenticate(credential.token)?.let { User(it, credential.token) } } }
    }

    routing {
        get("/health") { db.tx { query("SELECT 1") { } }; call.respondText("ok") }

        get("/photos/{file}") {
            val id = uuid(call.parameters["file"]?.removeSuffix(".jpg"))
            val file = photos.file(id)
            if (!file.isFile) notFound()
            call.response.cacheControl(CacheControl.MaxAge(maxAgeSeconds = 31_536_000))
            call.respondFile(file)
        }

        rateLimit(AuthLimit) {
            post("/auth/register") {
                val response = accounts.register(call.receive())
                demo?.welcome(UUID.fromString(response.profile.id))
                call.respond(HttpStatusCode.Created, response)
            }
            post("/auth/login") { call.respond(accounts.login(call.receive())) }
        }

        authenticate {
            post("/auth/logout") { accounts.logout(call.user.token); call.respond(HttpStatusCode.NoContent) }

            route("/me") {
                get { call.respond(accounts.me(call.me)) }
                put { call.respond(accounts.update(call.me, call.receive())) }
                put("/location") {
                    accounts.setLocation(call.me, call.receive())
                    call.respond(HttpStatusCode.NoContent)
                }
                post("/delete") {
                    val partners = dating.matchPartners(call.me)
                    accounts.delete(call.me, call.receive<DeleteAccountRequest>().password)
                    partners.forEach { (other, match) -> hub.send(other, LiveEvent(matchRemoved = match.toString())) }
                    call.respond(HttpStatusCode.NoContent)
                }
                post("/photos") {
                    val bytes = call.receiveChannel().readRemaining(Rules.MAX_PHOTO_BYTES + 1L).readByteArray()
                    if (bytes.size > Rules.MAX_PHOTO_BYTES) {
                        throw ApiException(HttpStatusCode.PayloadTooLarge, Problem.PHOTO_TOO_LARGE)
                    }
                    call.respond(HttpStatusCode.Created, accounts.addPhoto(call.me, bytes))
                }
                post("/photos/{id}/main") { call.respond(accounts.makeMainPhoto(call.me, uuid(call.parameters["id"]))) }
                delete("/photos/{id}") { call.respond(accounts.deletePhoto(call.me, uuid(call.parameters["id"]))) }
            }

            get("/discover") { call.respond(dating.discover(call.me)) }
            get("/search") {
                val q = call.request.queryParameters
                call.respond(
                    dating.search(
                        call.me,
                        SearchFilters(
                            text = q["q"].orEmpty().take(100),
                            interests = q.getAll("interest").orEmpty().take(Interests.keys.size),
                            goal = q["goal"]?.let { name -> Goal.entries.find { it.name == name } },
                            minAge = q["minAge"]?.toIntOrNull(),
                            maxAge = q["maxAge"]?.toIntOrNull(),
                            maxDistanceKm = q["maxDistanceKm"]?.toIntOrNull(),
                            offset = q["offset"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        ),
                    ),
                )
            }
            get("/likes") { call.respond(dating.likesMe(call.me)) }

            post("/swipes") {
                val request = call.receive<SwipeRequest>()
                val target = uuid(request.userId)
                val result = dating.swipe(call.me, target, request.action)
                result.theirs?.let { hub.send(target, LiveEvent(newMatch = it)) }
                call.respond(SwipeResponse(result.mine))
            }
            post("/swipes/undo") { call.respond(UndoResponse(dating.undo(call.me))) }

            route("/matches") {
                get { call.respond(dating.matches(call.me)) }
                delete("/{id}") {
                    val id = uuid(call.parameters["id"])
                    val other = dating.unmatch(call.me, id)
                    hub.send(other, LiveEvent(matchRemoved = id.toString()))
                    call.respond(HttpStatusCode.NoContent)
                }
                get("/{id}/messages") {
                    val before = call.request.queryParameters["before"]?.toLongOrNull()
                    call.respond(dating.messages(call.me, uuid(call.parameters["id"]), before))
                }
                post("/{id}/messages") {
                    val (message, other) =
                        dating.send(call.me, uuid(call.parameters["id"]), call.receive<SendMessageRequest>().text)
                    hub.send(other, LiveEvent(message = message))
                    hub.send(call.me, LiveEvent(message = message))
                    call.respond(HttpStatusCode.Created, message)
                }
                post("/{id}/call") {
                    val id = uuid(call.parameters["id"])
                    val signal = call.receive<CallSignal>()
                    val other = dating.partner(call.me, id)
                    if (signal.callId.length > 64 || (signal.sdp?.length ?: 0) > 50_000) badRequest(Problem.INVALID_REQUEST)
                    if (signal.step == CallStep.INVITE && !hub.isOnline(other)) conflict(Problem.NOT_ONLINE)
                    val event = LiveEvent(call = CallEvent(id.toString(), call.me.toString(), signal))
                    hub.send(other, event)
                    // Se a pessoa atendeu em um aparelho, os outros param de tocar.
                    if (signal.step == CallStep.ACCEPT || signal.step == CallStep.DECLINE) hub.send(call.me, event)
                    call.respond(HttpStatusCode.NoContent)
                }
                post("/{id}/read") {
                    dating.markRead(call.me, uuid(call.parameters["id"]))
                    call.respond(HttpStatusCode.NoContent)
                }
            }

            get("/calls/config") {
                val server = turn ?: throw ApiException(HttpStatusCode.ServiceUnavailable, Problem.CALLS_UNAVAILABLE)
                call.respond(server.credentialsFor(call.me, call.request.host()))
            }

            route("/users/{id}") {
                post("/block") {
                    val target = uuid(call.parameters["id"])
                    val match = dating.block(call.me, target)
                    if (match != null) hub.send(target, LiveEvent(matchRemoved = match.toString()))
                    call.respond(HttpStatusCode.NoContent)
                }
                post("/report") {
                    val target = uuid(call.parameters["id"])
                    val match = dating.report(call.me, target, call.receive())
                    if (match != null) hub.send(target, LiveEvent(matchRemoved = match.toString()))
                    call.respond(HttpStatusCode.NoContent)
                }
            }

            webSocket("/ws") {
                val me = call.me
                hub.add(me, this)
                try {
                    // O app só escuta; ler aqui mantém a conexão até o outro lado fechar.
                    for (frame in incoming) Unit
                } finally {
                    hub.remove(me, this)
                }
            }
        }
    }
}

private data class User(val id: UUID, val token: String)

private val ApplicationCall.user: User get() = principal<User>()!!
private val ApplicationCall.me: UUID get() = user.id

private fun uuid(text: String?): UUID = try {
    UUID.fromString(text ?: notFound())
} catch (_: IllegalArgumentException) {
    notFound()
}
