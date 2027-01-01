package app.pertinho.server

import app.pertinho.core.Gender
import app.pertinho.core.Goal
import java.awt.Color
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.time.LocalDate
import java.util.UUID

/** Perfis fictícios para experimentar o app sozinho. Só existem com SEED_DEMO=true. */
class Demo(private val db: Database, private val photos: PhotoStore) {
    private class Person(val name: String, val age: Int, val gender: Gender, val city: String, val bio: String, vararg val interests: String)

    private val people = listOf(
        Person("Marina", 27, Gender.WOMAN, "São Paulo", "Fotógrafa de fim de semana, sempre atrás da melhor luz.", "photography", "coffee", "travel"),
        Person("Bruna", 31, Gender.WOMAN, "Curitiba", "Trilha de manhã, vinho à noite.", "hiking", "wine", "cinema"),
        Person("Letícia", 24, Gender.WOMAN, "Recife", "Me ensina a surfar que eu te ensino a dançar.", "beach", "dance", "music"),
        Person("Camila", 35, Gender.WOMAN, "Belo Horizonte", "Pão de queijo é assunto sério.", "cooking", "books", "dogs"),
        Person("Rafael", 29, Gender.MAN, "São Paulo", "Programador que cozinha melhor do que programa.", "cooking", "games", "coffee"),
        Person("Thiago", 33, Gender.MAN, "Florianópolis", "Troco o escritório pelo mar quando dá.", "surfing", "beach", "travel"),
        Person("Lucas", 26, Gender.MAN, "Porto Alegre", "Toco violão e aceito pedidos.", "music", "cinema", "barbecue"),
        Person("André", 38, Gender.MAN, "Rio de Janeiro", "Pai de dois gatos.", "cats", "books", "running"),
        Person("Alex", 28, Gender.NON_BINARY, "São Paulo", "Museu, feira de vinil e pastel.", "art", "music", "coffee"),
        Person("Noah", 30, Gender.NON_BINARY, "Salvador", "Aprendendo cerâmica, quebrando quase tudo.", "art", "beach", "plants"),
    )

    suspend fun seed() {
        db.tx {
            people.forEachIndexed { i, p ->
                val id = UUID.randomUUID()
                // Hash inválido de propósito: ninguém consegue entrar nessas contas.
                val created = exec(
                    """INSERT INTO users (id, email, password_hash, name, birth_date, gender, interested_in, goal, bio, city, interests)
                       VALUES (?, ?, '!', ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (email) DO NOTHING""",
                    id, "demo$i$DOMAIN", p.name, LocalDate.now().minusYears(p.age.toLong()).minusDays(30), p.gender.name,
                    Gender.entries.map { it.name }, Goal.entries[i % Goal.entries.size].name, p.bio, p.city, p.interests.toList(),
                )
                if (created == 1) {
                    exec("INSERT INTO photos VALUES (?, ?, 1)", photos.write(portrait(i)), id)
                }
            }
        }
    }

    /** Metade dos perfis fictícios já curte quem acabou de chegar, para dar para ver um match. */
    suspend fun welcome(user: UUID) {
        db.tx {
            exec(
                """INSERT INTO swipes (swiper_id, target_id, action)
                   SELECT d.id, me.id, 'LIKE' FROM users d, users me
                   WHERE me.id = ? AND d.email ~ '^demo[02468]@' AND d.email LIKE ?
                     AND d.gender = ANY (me.interested_in)""",
                user, "%$DOMAIN",
            )
        }
    }

    private fun portrait(i: Int): BufferedImage = BufferedImage(900, 1200, BufferedImage.TYPE_INT_RGB).apply {
        createGraphics().run {
            setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            val hue = i / 10f
            paint = GradientPaint(0f, 0f, Color.getHSBColor(hue, .35f, .95f), 900f, 1200f, Color.getHSBColor(hue + .12f, .6f, .6f))
            fillRect(0, 0, 900, 1200)
            color = Color.getHSBColor(hue + .5f, .35f, .45f)
            fillOval(130, 760, 640, 800)
            color = Color.getHSBColor(.07f, .25f + (i % 4) * .1f, .92f - (i % 4) * .14f)
            fillOval(290, 380, 320, 400)
            dispose()
        }
    }

    private companion object {
        const val DOMAIN = "@demo.pertinho.invalid"
    }
}
