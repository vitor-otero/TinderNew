package app.pertinho.server

import app.pertinho.core.Problem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID
import javax.imageio.ImageIO
import kotlin.math.max

/**
 * Guarda as fotos em disco. Toda foto é decodificada e salva de novo como JPEG, o que
 * descarta arquivos que não são imagem e remove metadados como a posição do GPS.
 */
class PhotoStore(private val dir: File) {
    init {
        check(dir.isDirectory || dir.mkdirs()) { "Não foi possível criar a pasta de fotos: $dir" }
        ImageIO.setUseCache(false)
    }

    suspend fun save(bytes: ByteArray): UUID = withContext(Dispatchers.IO) { write(decode(bytes)) }

    fun write(image: BufferedImage): UUID {
        val id = UUID.randomUUID()
        ImageIO.write(image, "jpg", file(id))
        return id
    }

    fun file(id: UUID) = File(dir, "$id.jpg")

    suspend fun delete(id: UUID) {
        withContext(Dispatchers.IO) { file(id).delete() }
    }

    private fun decode(bytes: ByteArray): BufferedImage {
        val stream = ImageIO.createImageInputStream(ByteArrayInputStream(bytes))
        val reader = ImageIO.getImageReaders(stream).asSequence().firstOrNull() ?: badRequest(Problem.PHOTO_INVALID)
        try {
            if (reader.formatName.lowercase() !in setOf("jpeg", "jpg", "png")) badRequest(Problem.PHOTO_INVALID)
            reader.input = stream
            val source = try {
                val (w, h) = reader.getWidth(0) to reader.getHeight(0)
                // Confere o tamanho antes de decodificar, para um arquivo pequeno não ocupar toda a memória.
                if (w.toLong() * h > MAX_PIXELS) badRequest(Problem.PHOTO_TOO_LARGE)
                reader.read(0)
            } catch (e: ApiException) {
                throw e
            } catch (_: Exception) {
                badRequest(Problem.PHOTO_INVALID)
            }
            val scale = minOf(1.0, MAX_SIDE.toDouble() / max(source.width, source.height))
            val w = max(1, (source.width * scale).toInt())
            val h = max(1, (source.height * scale).toInt())
            return BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).apply {
                createGraphics().run {
                    setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
                    drawImage(source, 0, 0, w, h, Color.WHITE, null)
                    dispose()
                }
            }
        } finally {
            reader.dispose()
        }
    }

    private companion object {
        const val MAX_PIXELS = 50_000_000L
        const val MAX_SIDE = 1440
    }
}
