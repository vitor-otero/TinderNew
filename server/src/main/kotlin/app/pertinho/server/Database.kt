package app.pertinho.server

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet

class Database(url: String, user: String, password: String) : AutoCloseable {
    private val pool = HikariDataSource(HikariConfig().apply {
        jdbcUrl = url
        username = user
        this.password = password
        maximumPoolSize = 10
        isAutoCommit = false
    })

    init {
        Flyway.configure().dataSource(pool).load().migrate()
    }

    /** Roda o bloco em uma transação: confirma no fim ou desfaz tudo se algo falhar. */
    suspend fun <T> tx(block: Connection.() -> T): T = withContext(Dispatchers.IO) {
        pool.connection.use { c ->
            try {
                c.block().also { c.commit() }
            } catch (e: Throwable) {
                c.rollback()
                throw e
            }
        }
    }

    override fun close() = pool.close()
}

private fun PreparedStatement.bind(args: Array<out Any?>) = args.forEachIndexed { i, arg ->
    when (arg) {
        is Collection<*> -> setArray(i + 1, connection.createArrayOf("text", arg.toTypedArray()))
        else -> setObject(i + 1, arg)
    }
}

fun <T> Connection.query(sql: String, vararg args: Any?, map: (ResultSet) -> T): List<T> =
    prepareStatement(sql).use { st ->
        st.bind(args)
        st.executeQuery().use { rs -> buildList { while (rs.next()) add(map(rs)) } }
    }

fun Connection.exec(sql: String, vararg args: Any?): Int =
    prepareStatement(sql).use { st -> st.bind(args); st.executeUpdate() }

@Suppress("UNCHECKED_CAST")
fun ResultSet.strings(column: String): List<String> = (getArray(column).array as Array<String>).toList()
