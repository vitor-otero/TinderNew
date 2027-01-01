package app.pertinho.server

import app.pertinho.core.LiveEvent
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.sendSerialized
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Conexões abertas de cada pessoa. Fica na memória, então vale para uma única instância do servidor. */
class LiveHub {
    private val sessions = ConcurrentHashMap<UUID, Set<DefaultWebSocketServerSession>>()

    fun add(user: UUID, session: DefaultWebSocketServerSession) {
        sessions.merge(user, setOf(session)) { old, new -> old + new }
    }

    fun remove(user: UUID, session: DefaultWebSocketServerSession) {
        sessions.computeIfPresent(user) { _, set -> (set - session).ifEmpty { null } }
    }

    fun isOnline(user: UUID) = sessions.containsKey(user)

    suspend fun send(user: UUID, event: LiveEvent) {
        sessions[user]?.forEach { session ->
            // Uma conexão que caiu não pode atrapalhar quem está enviando; o app recarrega ao reconectar.
            runCatching { session.sendSerialized(event) }
        }
    }
}
