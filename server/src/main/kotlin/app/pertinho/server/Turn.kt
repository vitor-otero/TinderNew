package app.pertinho.server

import app.pertinho.core.CallConfig
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Acesso ao coturn. Toda chamada passa por ele: funciona em qualquer rede e uma pessoa nunca
 * descobre o endereço IP da outra.
 */
class Turn(private val secret: String, private val host: String, private val port: Int) {
    /** Senha que vence sozinha, no formato "use-auth-secret" do coturn. */
    fun credentialsFor(user: UUID, requestHost: String): CallConfig {
        val username = "${System.currentTimeMillis() / 1000 + 6 * 3600}:$user"
        val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(secret.toByteArray(), "HmacSHA1")) }
        val address = "${host.ifBlank { requestHost }}:$port"
        return CallConfig(
            urls = listOf("turn:$address?transport=udp", "turn:$address?transport=tcp"),
            username = username,
            credential = Base64.getEncoder().encodeToString(mac.doFinal(username.toByteArray())),
        )
    }
}
