package app.pertinho.core

/** Regras usadas tanto pelo app (validação na tela) quanto pelo backend (validação final). */
object Rules {
    const val MIN_AGE = 18
    const val MAX_AGE = 99
    const val MIN_PASSWORD = 8

    /** O bcrypt só considera os primeiros 72 bytes. */
    const val MAX_PASSWORD_BYTES = 72
    const val MAX_NAME = 40
    const val MAX_BIO = 500
    const val MAX_CITY = 80
    const val MAX_INTERESTS = 10
    const val MAX_INTEREST_LENGTH = 30
    const val MAX_PHOTOS = 6
    const val MAX_PHOTO_BYTES = 8 * 1024 * 1024
    const val MAX_MESSAGE = 2000
    const val MAX_DISTANCE_KM = 500

    private val emailRegex = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$")

    fun emailError(email: String): Problem? =
        if (email.length <= 254 && emailRegex.matches(email.trim())) null else Problem.INVALID_EMAIL

    fun passwordError(password: String): Problem? = when {
        password.length < MIN_PASSWORD -> Problem.PASSWORD_TOO_SHORT
        password.encodeToByteArray().size > MAX_PASSWORD_BYTES -> Problem.PASSWORD_TOO_LONG
        else -> null
    }

    fun nameError(name: String): Problem? = when {
        name.isBlank() -> Problem.NAME_REQUIRED
        name.trim().length > MAX_NAME -> Problem.NAME_TOO_LONG
        else -> null
    }

    fun profileError(r: UpdateProfileRequest): Problem? = nameError(r.name) ?: when {
        r.interestedIn.isEmpty() -> Problem.INTERESTED_IN_REQUIRED
        r.bio.length > MAX_BIO -> Problem.BIO_TOO_LONG
        r.city.length > MAX_CITY -> Problem.CITY_TOO_LONG
        r.interests.size > MAX_INTERESTS -> Problem.TOO_MANY_INTERESTS
        r.interests.any { it.isBlank() || it.length > MAX_INTEREST_LENGTH } -> Problem.INTEREST_TOO_LONG
        r.minAge < MIN_AGE || r.maxAge > MAX_AGE || r.minAge > r.maxAge -> Problem.AGE_RANGE_INVALID
        r.maxDistanceKm !in 1..MAX_DISTANCE_KM -> Problem.DISTANCE_INVALID
        else -> null
    }

    fun messageError(text: String): Problem? = when {
        text.isBlank() -> Problem.MESSAGE_EMPTY
        text.length > MAX_MESSAGE -> Problem.MESSAGE_TOO_LONG
        else -> null
    }

    /**
     * Converte "31/12/1990" em "1990-12-31"; devolve null se a data não existe.
     * Com [monthFirst], lê no formato americano: "12/31/1990".
     */
    fun parseDate(text: String, monthFirst: Boolean = false): String? {
        val parts = text.trim().split("/")
        if (parts.size != 3 || parts[2].length != 4) return null
        val day = parts[if (monthFirst) 1 else 0].toIntOrNull() ?: return null
        val month = parts[if (monthFirst) 0 else 1].toIntOrNull() ?: return null
        val year = parts[2].toIntOrNull() ?: return null
        if (year < 1900 || month !in 1..12) return null
        val leap = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
        val days = when (month) {
            2 -> if (leap) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
        if (day !in 1..days) return null
        return "$year-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"
    }
}
