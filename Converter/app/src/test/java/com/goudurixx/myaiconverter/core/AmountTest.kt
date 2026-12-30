package com.goudurixx.myaiconverter.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AmountTest {

    @Test
    fun `french amount survives an edit`() {
        val shown = formatAmount(12.5, Locale.FRANCE)
        assertEquals("12,50", shown)
        assertEquals("12,50", sanitizeAmount(shown + "7", Locale.FRANCE))
        assertEquals(12.5, parseAmount(shown)!!, 0.0)
    }

    @Test
    fun `dot and comma are both accepted`() {
        assertEquals("1,5", sanitizeAmount("1.5", Locale.FRANCE))
        assertEquals("1.5", sanitizeAmount("1,5", Locale.US))
        assertEquals(1.5, parseAmount("1,5")!!, 0.0)
        assertEquals(1.5, parseAmount("1.5")!!, 0.0)
    }

    @Test
    fun `sanitize keeps one separator and two decimals`() {
        assertEquals("1.23", sanitizeAmount("1.2.34", Locale.US))
        assertEquals("1234", sanitizeAmount("1a2 3-4", Locale.US))
    }

    @Test
    fun `amounts formatted with arabic digits can be parsed`() {
        assertEquals(12.5, parseAmount("١٢٫٥٠")!!, 0.0)
    }

    @Test
    fun `text without a number is not an amount`() {
        assertNull(parseAmount(""))
        assertNull(parseAmount("."))
    }

    @Test
    fun `text being typed is not reformatted`() {
        assertTrue(showsAmount("1", 1.0))
        assertTrue(showsAmount("1.", 1.0))
        assertTrue(showsAmount("0.", null))
        assertTrue(showsAmount("", null))
        assertFalse(showsAmount("12", null))
        assertFalse(showsAmount("", 1.0))
        assertFalse(showsAmount("1", 2.0))
    }
}
