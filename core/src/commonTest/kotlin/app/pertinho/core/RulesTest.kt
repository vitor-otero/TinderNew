package app.pertinho.core

import kotlin.test.*

class RulesTest {
    @Test fun dates() {
        assertEquals("1990-12-31", Rules.parseDate("31/12/1990"))
        assertEquals("2000-02-29", Rules.parseDate("29/02/2000"))
        assertNull(Rules.parseDate("29/02/2001"))
        assertNull(Rules.parseDate("31/04/1990"))
        assertNull(Rules.parseDate("1990-12-31"))
        assertEquals("1990-12-31", Rules.parseDate("12/31/1990", monthFirst = true))
        assertNull(Rules.parseDate("31/12/1990", monthFirst = true))
    }

    @Test fun credentials() {
        assertNull(Rules.emailError("ana@exemplo.com"))
        assertNotNull(Rules.emailError("ana@exemplo"))
        assertNotNull(Rules.passwordError("1234567"))
        assertNotNull(Rules.passwordError("é".repeat(37)))
        assertNull(Rules.passwordError("senha-boa"))
    }
}
