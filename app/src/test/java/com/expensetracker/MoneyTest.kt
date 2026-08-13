package com.expensetracker

import com.expensetracker.ui.util.Money
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `parses plain amount`() {
        assertEquals(50000L, Money.parseToMinor("500"))
        assertEquals(12999L, Money.parseToMinor("129.99"))
    }

    @Test
    fun `parses amounts with separators and currency symbols`() {
        assertEquals(123450L, Money.parseToMinor("1,234.50"))
        assertEquals(123450L, Money.parseToMinor("₹ 1,234.50"))
        assertEquals(1299L, Money.parseToMinor("$12.99"))
    }

    @Test
    fun `rejects invalid input`() {
        assertNull(Money.parseToMinor(""))
        assertNull(Money.parseToMinor("abc"))
        assertNull(Money.parseToMinor("12.3.4"))
    }

    @Test
    fun `converts decimal doubles without float drift`() {
        assertEquals(12999L, Money.minorFromDouble(129.99))
        assertEquals(10L, Money.minorFromDouble(0.1))
    }

    @Test
    fun `formats minor units with currency symbol`() {
        assertEquals("$1,234.50", Money.formatMinor(123450L, Locale.US))
    }
}
