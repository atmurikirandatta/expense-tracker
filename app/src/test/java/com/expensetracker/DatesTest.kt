package com.expensetracker

import com.expensetracker.ui.util.Dates
import com.expensetracker.ui.util.Dates.endEpochDay
import com.expensetracker.ui.util.Dates.startEpochDay
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class DatesTest {

    @Test
    fun `month range covers first to last day`() {
        val july = YearMonth.of(2026, 7)
        assertEquals(LocalDate.of(2026, 7, 1).toEpochDay(), july.startEpochDay())
        assertEquals(LocalDate.of(2026, 7, 31).toEpochDay(), july.endEpochDay())
    }

    @Test
    fun `leap february ends on the 29th`() {
        val feb = YearMonth.of(2028, 2)
        assertEquals(LocalDate.of(2028, 2, 29).toEpochDay(), feb.endEpochDay())
    }

    @Test
    fun `parses iso dates and falls back to today`() {
        assertEquals(LocalDate.of(2026, 7, 15), Dates.parseIsoOrToday("2026-07-15"))
        assertEquals(LocalDate.now(), Dates.parseIsoOrToday("not a date"))
        assertEquals(LocalDate.now(), Dates.parseIsoOrToday(null))
    }
}
