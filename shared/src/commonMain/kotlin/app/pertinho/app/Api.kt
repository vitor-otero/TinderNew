package app.pertinho.app

import app.pertinho.core.*
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.receiveDeserialized
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.http.*
import io.ktor.serialization.kotlinx.KotlinxWebsocketSerializationConverter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

open class ApiFailure(private val problem: Problem) : Exception(problem.name) {
    open fun text(t: Strings): String = t.problem(problem)
}
class SessionExpired : ApiFailure(Problem.SIGNED_OUT)
class Offline : ApiFailure(Problem.UNKNOWN) {
    override fun text(t: Strings) = t.offline
}

class Api(serverUrl: String) {
    private val base = serverUrl.trimEnd('/')
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    var token: String? = null

    private val http = HttpClient {
        install(ContentNegotiation) { json(json) }
        install(WebSockets) {
            pingIntervalMillis = 20_000
            contentConverter = KotlinxWebsocketSerializationConverter(json)
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 30_000
        }
    }

    fun photoUrl(photo: Photo) = base + photo.path

    suspend fun register(r: RegisterRequest): AuthResponse = call(HttpMethod.Post, "/auth/register", r).body()
    suspend fun login(r: LoginRequest): AuthResponse = call(HttpMethod.Post, "/auth/login", r).body()
    suspend fun logout() { call(HttpMethod.Post, "/auth/logout") }

    suspend fun me(): MyProfile = call(HttpMethod.Get, "/me").body()
    suspend fun update(r: UpdateProfileRequest): MyProfile = call(HttpMethod.Put, "/me", r).body()
    suspend fun setLocation(lat: Double, lon: Double) { call(HttpMethod.Put, "/me/location", LocationRequest(lat, lon)) }
    suspend fun deleteAccount(password: String) { call(HttpMethod.Post, "/me/delete", DeleteAccountRequest(password)) }
    suspend fun addPhoto(jpeg: ByteArray): MyProfile = send {
        method = HttpMethod.Post
        url("$base/me/photos")
        contentType(ContentType.Image.JPEG)
        setBody(jpeg)
        timeout { requestTimeoutMillis = 120_000 }
    }.body()
    suspend fun makeMainPhoto(id: String): MyProfile = call(HttpMethod.Post, "/me/photos/$id/main").body()
    suspend fun deletePhoto(id: String): MyProfile = call(HttpMethod.Delete, "/me/photos/$id").body()

    suspend fun discover(): List<PublicProfile> = call(HttpMethod.Get, "/discover").body()
    suspend fun search(
        text: String, interests: List<String>, goal: Goal?, minAge: Int, maxAge: Int, maxKm: Int, offset: Int,
    ): List<PublicProfile> = send {
        url("$base/search")
        parameter("q", text)
        interests.forEach { parameter("interest", it) }
        if (goal != null) parameter("goal", goal.name)
        parameter("minAge", minAge)
        parameter("maxAge", maxAge)
        parameter("maxDistanceKm", maxKm)
        parameter("offset", offset)
    }.body()
    suspend fun likes(): List<PublicProfile> = call(HttpMethod.Get, "/likes").body()
    suspend fun swipe(userId: String, action: SwipeAction): Match? =
        call(HttpMethod.Post, "/swipes", SwipeRequest(userId, action)).body<SwipeResponse>().match
    suspend fun undo(): PublicProfile = call(HttpMethod.Post, "/swipes/undo").body<UndoResponse>().profile

    suspend fun matches(): List<Match> = call(HttpMethod.Get, "/matches").body()
    suspend fun unmatch(id: String) { call(HttpMethod.Delete, "/matches/$id") }
    suspend fun messages(matchId: String, before: Long? = null): List<Message> =
        call(HttpMethod.Get, "/matches/$matchId/messages" + (before?.let { "?before=$it" } ?: "")).body()
    suspend fun sendMessage(matchId: String, text: String): Message =
        call(HttpMethod.Post, "/matches/$matchId/messages", SendMessageRequest(text)).body()
    suspend fun markRead(matchId: String) { call(HttpMethod.Post, "/matches/$matchId/read") }

    suspend fun callConfig(): CallConfig = call(HttpMethod.Get, "/calls/config").body()
    suspend fun signal(matchId: String, signal: CallSignal) { call(HttpMethod.Post, "/matches/$matchId/call", signal) }

    suspend fun block(userId: String) { call(HttpMethod.Post, "/users/$userId/block") }
    suspend fun report(userId: String, reason: ReportReason) {
        call(HttpMethod.Post, "/users/$userId/report", ReportRequest(reason))
    }

    /** Fica recebendo eventos até a conexão cair. */
    suspend fun listen(onConnected: suspend () -> Unit, onEvent: suspend (LiveEvent) -> Unit) {
        http.webSocket({
            url("ws" + base.removePrefix("http") + "/ws")
            token?.let(::bearerAuth)
        }) {
            onConnected()
            while (true) onEvent(receiveDeserialized())
        }
    }

    private suspend fun call(method: HttpMethod, path: String, body: Any? = null) = send {
        this.method = method
        url(base + path)
        when (body) {
            null -> Unit
            is RegisterRequest -> jsonBody(body)
            is LoginRequest -> jsonBody(body)
            is UpdateProfileRequest -> jsonBody(body)
            is LocationRequest -> jsonBody(body)
            is DeleteAccountRequest -> jsonBody(body)
            is SwipeRequest -> jsonBody(body)
            is SendMessageRequest -> jsonBody(body)
            is ReportRequest -> jsonBody(body)
            is CallSignal -> jsonBody(body)
            else -> error("Corpo sem suporte: $body")
        }
    }

    private inline fun <reified T> HttpRequestBuilder.jsonBody(body: T) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private suspend fun send(configure: HttpRequestBuilder.() -> Unit): HttpResponse {
        val response = try {
            http.request { configure(); token?.let(::bearerAuth) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw Offline()
        }
        if (response.status.isSuccess()) return response
        if (response.status == HttpStatusCode.Unauthorized && token != null) throw SessionExpired()
        throw ApiFailure(runCatching { response.body<ApiError>().code }.getOrDefault(Problem.UNKNOWN))
    }
}
