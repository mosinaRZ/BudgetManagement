package ir.hamedan.budgetmanagement.utils

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException

/**
 * Repairs emoji icons that were saved as mis-decoded UTF-8 (app 1.2.1 shipped such a literal as the
 * default saving-goal icon). Correct icons are returned unchanged.
 */
object IconRepair {
    /** Windows-1252 characters for bytes 0x80..0x9F that differ from Latin-1. */
    private val CP1252: Map<Char, Int> = mapOf(
        '\u20AC' to 0x80, '\u201A' to 0x82, '\u0192' to 0x83, '\u201E' to 0x84, '\u2026' to 0x85,
        '\u2020' to 0x86, '\u2021' to 0x87, '\u02C6' to 0x88, '\u2030' to 0x89, '\u0160' to 0x8A,
        '\u2039' to 0x8B, '\u0152' to 0x8C, '\u017D' to 0x8E, '\u2018' to 0x91, '\u2019' to 0x92,
        '\u201C' to 0x93, '\u201D' to 0x94, '\u2022' to 0x95, '\u2013' to 0x96, '\u2014' to 0x97,
        '\u02DC' to 0x98, '\u2122' to 0x99, '\u0161' to 0x9A, '\u203A' to 0x9B, '\u0153' to 0x9C,
        '\u017E' to 0x9E, '\u0178' to 0x9F
    )

    fun repair(value: String): String {
        if (value.length < 3) return value
        val bytes = ByteArray(value.length)
        value.forEachIndexed { i, c ->
            val b = CP1252[c] ?: c.code.takeIf { it <= 0xFF } ?: return value
            bytes[i] = b.toByte()
        }
        // Emoji start with a three- or four-byte UTF-8 lead byte.
        if ((bytes[0].toInt() and 0xFF) < 0xE2) return value
        val decoded = try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            return value
        }
        return if (decoded.codePoints().allMatch { it >= 0x200D }) decoded else value
    }
}