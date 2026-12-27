package ir.hamedan.budgetmanagement.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class IconRepairTest {
    /** The literal shipped as the default goal icon in 1.2.1 (UTF-8 bytes read as Windows-1252). */
    @Test fun `the shipped mojibake is repaired`() {
        assertEquals("\uD83C\uDFAF", IconRepair.repair("\u00F0\u0178\u017D\u00AF"))
    }

    @Test fun `latin-1 mojibake with control characters is repaired`() {
        assertEquals("\uD83C\uDFAF", IconRepair.repair("\u00F0\u009F\u008E\u00AF"))
    }

    @Test fun `valid icons and ordinary text are unchanged`() {
        listOf("🎯", "📁", "✈️", "❤️", "", "abc", "été", "پس‌انداز", "ab\u00F0").forEach {
            assertEquals(it, IconRepair.repair(it))
        }
    }
}