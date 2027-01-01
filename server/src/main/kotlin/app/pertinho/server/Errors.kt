package app.pertinho.server

import io.ktor.http.HttpStatusCode

/** Erro com mensagem que pode ser mostrada à pessoa no app. */
class ApiException(val status: HttpStatusCode, override val message: String) : Exception(message)

fun badRequest(message: String): Nothing = throw ApiException(HttpStatusCode.BadRequest, message)
fun notFound(message: String = "Não encontrado."): Nothing = throw ApiException(HttpStatusCode.NotFound, message)
fun conflict(message: String): Nothing = throw ApiException(HttpStatusCode.Conflict, message)
