package ir.hamedan.budgetmanagement.utils

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object DateUtils {

    val PERSIAN_MONTH_NAMES = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    val ENGLISH_MONTH_NAMES = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    fun getFormattedHeaderDate(isPersian: Boolean): String {
        return if (isPersian) getFormattedPersianDate() else getFormattedEnglishDate()
    }

    private fun getFormattedEnglishDate(): String {
        val current = LocalDate.now()
        val formatter = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.ENGLISH)
        return current.format(formatter)
    }

    private fun getFormattedPersianDate(): String {
        val current = LocalDate.now()
        val (jalaliYear, jalaliMonth, jalaliDay, dayName) = toJalaliFull(current)
        return "$dayName $jalaliDay ${PERSIAN_MONTH_NAMES[jalaliMonth - 1]} $jalaliYear"
    }

    fun getDaysInJalaliMonth(year: Int, month: Int): Int {
        return when (month) {
            in 1..6 -> 31
            in 7..11 -> 30
            12 -> if (isJalaliLeapYear(year)) 30 else 29
            else -> 30
        }
    }

    /** A year is leap when the next Farvardin 1 is 366 days later. */
    private fun isJalaliLeapYear(year: Int): Boolean =
        ChronoUnit.DAYS.between(farvardinFirst(year), farvardinFirst(year + 1)) == 366L

    /** Years where the 33-year leap cycle of the Jalali calendar is re-phased (Borkowski's table). */
    private val JALALI_BREAKS = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
        1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
    )

    /** Gregorian date of Farvardin 1 of [year] (the algorithm used by jalaali-js). */
    private fun farvardinFirst(year: Int): LocalDate {
        require(year >= JALALI_BREAKS.first() && year < JALALI_BREAKS.last()) { "Jalali year out of range." }
        val gregorianYear = year + 621
        var jalaliLeaps = -14
        var previous = JALALI_BREAKS[0]
        var jump = 0
        for (i in 1 until JALALI_BREAKS.size) {
            val next = JALALI_BREAKS[i]
            jump = next - previous
            if (year < next) break
            jalaliLeaps += jump / 33 * 8 + jump % 33 / 4
            previous = next
        }
        val sinceBreak = year - previous
        jalaliLeaps += sinceBreak / 33 * 8 + (sinceBreak % 33 + 3) / 4
        if (jump % 33 == 4 && jump - sinceBreak == 4) jalaliLeaps += 1
        val gregorianLeaps = gregorianYear / 4 - (gregorianYear / 100 + 1) * 3 / 4 - 150
        return LocalDate.of(gregorianYear, 3, 1).plusDays((20 + jalaliLeaps - gregorianLeaps - 1).toLong())
    }

    fun toJalali(date: LocalDate): Triple<Int, Int, Int> {
        var year = date.year - 621
        var start = farvardinFirst(year)
        if (date.isBefore(start)) {
            year -= 1
            start = farvardinFirst(year)
        }
        val dayOfYear = ChronoUnit.DAYS.between(start, date).toInt()
        return if (dayOfYear < 186) {
            Triple(year, dayOfYear / 31 + 1, dayOfYear % 31 + 1)
        } else {
            val secondHalf = dayOfYear - 186
            Triple(year, secondHalf / 30 + 7, secondHalf % 30 + 1)
        }
    }

    /**
     * Inverse of [toJalali]. A day the month does not have (31 Mehr, 30 Esfand of a common year)
     * becomes the month's last day.
     */
    fun fromJalali(year: Int, month: Int, day: Int): LocalDate {
        val m = month.coerceIn(1, 12)
        val d = day.coerceIn(1, getDaysInJalaliMonth(year, m))
        val dayOfYear = if (m <= 6) (m - 1) * 31 + d - 1 else 186 + (m - 7) * 30 + d - 1
        return farvardinFirst(year).plusDays(dayOfYear.toLong())
    }

    fun formatTimestamp(millis: Long, isPersian: Boolean): String {
        val localDate = Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

        return if (isPersian) {
            val (jYear, jMonth, jDay) = toJalali(localDate)
            "$jYear/${jMonth.toString().padStart(2, '0')}/${jDay.toString().padStart(2, '0')}"
        } else {
            val formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.ENGLISH)
            localDate.format(formatter)
        }
    }


    /**
     * Returns the calendar-day distance from today to the supplied timestamp.
     * Using local dates avoids treating a 16-hour remainder as "0 days".
     */
    fun daysUntil(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val target = Instant.ofEpochMilli(timestampMillis).atZone(zoneId).toLocalDate()
        return ChronoUnit.DAYS.between(today, target)
    }

    private fun toJalaliFull(date: LocalDate): Quadruple<Int, Int, Int, String> {
        val (year, month, day) = toJalali(date)
        val jDayNames = arrayOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")
        val dayOfWeekIndex = (date.dayOfWeek.value + 1) % 7
        return Quadruple(year, month, day, jDayNames[dayOfWeekIndex])
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}