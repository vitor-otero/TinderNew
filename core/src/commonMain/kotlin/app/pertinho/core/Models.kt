package app.pertinho.core

import kotlinx.serialization.Serializable

@Serializable
enum class Gender { WOMAN, MAN, NON_BINARY }

@Serializable
enum class SwipeAction { LIKE, PASS }

@Serializable
enum class ReportReason { FAKE_PROFILE, INAPPROPRIATE, HARASSMENT, UNDERAGE, SPAM, OTHER }

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val name: String,
    /** Formato ISO: AAAA-MM-DD */
    val birthDate: String,
    val gender: Gender,
    val interestedIn: Set<Gender>,
)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class AuthResponse(val token: String, val profile: MyProfile)

@Serializable
data class Photo(val id: String, val path: String)

@Serializable
data class MyProfile(
    val id: String,
    val email: String,
    val name: String,
    val birthDate: String,
    val age: Int,
    val gender: Gender,
    val interestedIn: Set<Gender>,
    val bio: String,
    val city: String,
    val interests: List<String>,
    val minAge: Int,
    val maxAge: Int,
    val maxDistanceKm: Int,
    val visible: Boolean,
    val hasLocation: Boolean,
    val photos: List<Photo>,
)

@Serializable
data class UpdateProfileRequest(
    val name: String,
    val gender: Gender,
    val interestedIn: Set<Gender>,
    val bio: String,
    val city: String,
    val interests: List<String>,
    val minAge: Int,
    val maxAge: Int,
    val maxDistanceKm: Int,
    val visible: Boolean,
)

@Serializable
data class LocationRequest(val latitude: Double, val longitude: Double)

/** Perfil visto por outras pessoas. Nunca traz e-mail, data de nascimento ou coordenadas. */
@Serializable
data class PublicProfile(
    val id: String,
    val name: String,
    val age: Int,
    val gender: Gender,
    val bio: String,
    val city: String,
    val interests: List<String>,
    val distanceKm: Int?,
    val photos: List<Photo>,
)

@Serializable
data class SwipeRequest(val userId: String, val action: SwipeAction)

@Serializable
data class SwipeResponse(val match: Match? = null)

@Serializable
data class UndoResponse(val profile: PublicProfile)

@Serializable
data class Match(
    val id: String,
    val profile: PublicProfile,
    val createdAt: Long,
    val lastMessage: Message? = null,
    val unread: Int = 0,
)

@Serializable
data class Message(
    val id: Long,
    val matchId: String,
    val senderId: String,
    val text: String,
    val createdAt: Long,
)

@Serializable
data class SendMessageRequest(val text: String)

@Serializable
data class ReportRequest(val reason: ReportReason, val details: String = "")

@Serializable
data class DeleteAccountRequest(val password: String)

/** Evento enviado pelo servidor no WebSocket `/ws`. */
@Serializable
data class LiveEvent(
    val message: Message? = null,
    val newMatch: Match? = null,
    val matchRemoved: String? = null,
)

@Serializable
data class ApiError(val message: String)
