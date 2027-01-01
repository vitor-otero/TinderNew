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

    fun emailError(email: String): String? =
        if (email.length <= 254 && emailRegex.matches(email.trim())) null else "Digite um e-mail válido."

    fun passwordError(password: String): String? = when {
        password.length < MIN_PASSWORD -> "A senha precisa ter pelo menos $MIN_PASSWORD caracteres."
        password.encodeToByteArray().size > MAX_PASSWORD_BYTES -> "A senha é longa demais."
        else -> null
    }

    fun nameError(name: String): String? = when {
        name.isBlank() -> "Digite seu nome."
        name.trim().length > MAX_NAME -> "O nome pode ter até $MAX_NAME caracteres."
        else -> null
    }

    fun profileError(r: UpdateProfileRequest): String? = nameError(r.name) ?: when {
        r.interestedIn.isEmpty() -> "Escolha quem você quer conhecer."
        r.bio.length > MAX_BIO -> "A bio pode ter até $MAX_BIO caracteres."
        r.city.length > MAX_CITY -> "O nome da cidade é longo demais."
        r.interests.size > MAX_INTERESTS -> "Escolha até $MAX_INTERESTS interesses."
        r.interests.any { it.isBlank() || it.length > MAX_INTEREST_LENGTH } ->
            "Cada interesse pode ter até $MAX_INTEREST_LENGTH caracteres."
        r.minAge < MIN_AGE || r.maxAge > MAX_AGE || r.minAge > r.maxAge -> "Faixa de idade inválida."
        r.maxDistanceKm !in 1..MAX_DISTANCE_KM -> "Distância inválida."
        else -> null
    }

    fun messageError(text: String): String? = when {
        text.isBlank() -> "Escreva uma mensagem."
        text.length > MAX_MESSAGE -> "A mensagem pode ter até $MAX_MESSAGE caracteres."
        else -> null
    }

    /** Converte "31/12/1990" em "1990-12-31"; devolve null se a data não existe. */
    fun parseBrazilianDate(text: String): String? {
        val parts = text.trim().split("/")
        if (parts.size != 3 || parts[2].length != 4) return null
        val day = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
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
