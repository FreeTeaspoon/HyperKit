package dev.hyperkit.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HyperOverlaysTest {
    @Test
    fun safeSheetHeaderTitleKeepsShortLabelsIntact() {
        assertEquals("E-Form", safeSheetHeaderTitle("E-Form"))
        assertEquals("Booking rules", safeSheetHeaderTitle("Booking rules"))
        assertEquals("電子表格", safeSheetHeaderTitle("電子表格"))
    }

    @Test
    fun safeSheetHeaderTitleCapsLongLatinAndCjkLabels() {
        val longLatin = "Application Form for Estate Resident Shuttle Bus Pass Renewal 2026"
        val cappedLatin = safeSheetHeaderTitle(longLatin)
        assertTrue("Expected ellipsis on $cappedLatin", cappedLatin.endsWith("\u2026"))
        assertTrue("Expected capped length <= 21, got ${cappedLatin.length}", cappedLatin.length <= 21)

        val longCjk = "錦上路站上蓋物業會所設施預訂規則及條款細則"
        val cappedCjk = safeSheetHeaderTitle(longCjk)
        assertTrue("Expected ellipsis on $cappedCjk", cappedCjk.endsWith("\u2026"))
        assertTrue("Expected CJK capped length <= 11, got ${cappedCjk.length}", cappedCjk.length <= 11)
    }

    @Test
    fun memoryCacheStoresAndClearsEntries() {
        val cache = HyperMemoryCache()
        cache.put("facilities", listOf("Court 1", "Court 2"))
        assertEquals(listOf("Court 1", "Court 2"), cache.get<List<String>>("facilities"))
        cache.clear()
        assertEquals(null, cache.get<List<String>>("facilities"))
    }
}
