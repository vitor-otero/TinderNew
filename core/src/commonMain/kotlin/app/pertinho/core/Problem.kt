package app.pertinho.core

import kotlinx.serialization.Serializable

/** Tudo que pode dar errado. O servidor envia o código e o app escolhe o texto no idioma da pessoa. */
@Serializable
enum class Problem {
    UNKNOWN, INVALID_REQUEST, NOT_FOUND, TOO_MANY_ATTEMPTS, SIGNED_OUT,
    INVALID_EMAIL, EMAIL_TAKEN, WRONG_CREDENTIALS, WRONG_PASSWORD, PASSWORD_TOO_SHORT, PASSWORD_TOO_LONG,
    NAME_REQUIRED, NAME_TOO_LONG, BIRTH_DATE_INVALID, UNDERAGE, INTERESTED_IN_REQUIRED,
    BIO_TOO_LONG, CITY_TOO_LONG, TOO_MANY_INTERESTS, INTEREST_TOO_LONG, AGE_RANGE_INVALID, DISTANCE_INVALID,
    LOCATION_INVALID, PHOTO_INVALID, PHOTO_TOO_LARGE, TOO_MANY_PHOTOS,
    PROFILE_UNAVAILABLE, OWN_PROFILE, NOTHING_TO_UNDO, ALREADY_MATCHED, MATCH_GONE,
    MESSAGE_EMPTY, MESSAGE_TOO_LONG, NOT_ONLINE, CALLS_UNAVAILABLE,
}

/**
 * Interesses sugeridos. São gravados por esta chave, e não pelo texto traduzido, para que quem
 * usa o app em idiomas diferentes também tenha interesses em comum.
 */
object Interests {
    val keys = listOf(
        "music", "cinema", "travel", "cooking", "coffee", "books", "games", "beach", "hiking", "gym", "dance",
        "art", "photography", "dogs", "cats", "football", "barbecue", "running", "wine", "surfing", "plants",
    )
}
