package app.pertinho.server

import app.pertinho.core.Problem
import io.ktor.http.HttpStatusCode

class ApiException(val status: HttpStatusCode, val problem: Problem) : Exception(problem.name)

fun badRequest(problem: Problem): Nothing = throw ApiException(HttpStatusCode.BadRequest, problem)
fun notFound(problem: Problem = Problem.NOT_FOUND): Nothing = throw ApiException(HttpStatusCode.NotFound, problem)
fun conflict(problem: Problem): Nothing = throw ApiException(HttpStatusCode.Conflict, problem)
