package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

object DateUtils {
    private const val MILLIS_PER_DAY = 86_400_000L
    private const val MAX_CACHE_ENTRIES = 2048
    private val UTC_TZ: TimeZone = TimeZone.getTimeZone("UTC")

    private val displayDateCache = ConcurrentHashMap<Long, String>(128)
    private val shortDateCache = ConcurrentHashMap<Long, String>(128)
    private val isoDateCache = ConcurrentHashMap<Long, String>(128)
    private val yearMonthCache = ConcurrentHashMap<Long, String>(128)
    private val yearMonthDisplayCache = ConcurrentHashMap<String, String>(64)

    @Volatile
    var currencySymbol: String = "৳"

    @Volatile
    var pdfCurrencyCode: String = "BDT"

    @Volatile
    var activeLocale: Locale = Locale.US

    fun applyLanguageConfig(language: AppLanguage) {
        val changed = currencySymbol != language.currencySymbol ||
            pdfCurrencyCode != language.pdfCurrencyCode ||
            activeLocale != language.locale
        currencySymbol = language.currencySymbol
        pdfCurrencyCode = language.pdfCurrencyCode
        activeLocale = language.locale
        if (changed) {
            displayDateCache.clear()
            shortDateCache.clear()
            yearMonthDisplayCache.clear()
        }
    }

    private inline fun <K : Any, V : Any> cachedPut(cache: ConcurrentHashMap<K, V>, key: K, compute: () -> V): V {
        cache[key]?.let { return it }
        if (cache.size >= MAX_CACHE_ENTRIES) cache.clear()
        val computed = compute()
        cache[key] = computed
        return computed
    }

    private val utcCalendarLocal = ThreadLocal.withInitial {
        Calendar.getInstance(UTC_TZ)
    }

    private fun newUtcFormatter(pattern: String, locale: Locale): SimpleDateFormat =
        SimpleDateFormat(pattern, locale).apply { timeZone = UTC_TZ }

    private val isoDateFmtLocal = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = UTC_TZ
            isLenient = false
        }
    }

    private val reusableDateLocal = ThreadLocal.withInitial { Date(0L) }

    fun formatGroupedNumber(absAmount: Double, maxDecimals: Int): String {
        if (!absAmount.isFinite() || absAmount == 0.0) return "0"
        val cleanAbs = abs(absAmount)
        val scale = if (maxDecimals == 1) 10L else 100L
        if (cleanAbs < 9_000_000_000_000.0) {
            val scaled = kotlin.math.round(cleanAbs * scale).toLong()
            if (scaled == 0L) return "0"
            val intPart = scaled / scale
            val fracPart = (scaled % scale).toInt()
            val intDigits = intPart.toString()
            val len = intDigits.length
            val sb = StringBuilder(len + len / 3 + 4)
            for (i in 0 until len) {
                if (i > 0 && (len - i) % 3 == 0) sb.append(',')
                sb.append(intDigits[i])
            }
            if (fracPart > 0) {
                sb.append('.')
                if (maxDecimals == 2) {
                    val tens = fracPart / 10
                    val ones = fracPart % 10
                    sb.append(('0'.code + tens).toChar())
                    if (ones != 0) sb.append(('0'.code + ones).toChar())
                } else {
                    sb.append(('0'.code + fracPart).toChar())
                }
            }
            return sb.toString()
        }
        return cleanAbs.toLong().toString()
    }

    private fun formatEpochDay(epochDay: Long, formatter: SimpleDateFormat): String {
        val d = reusableDateLocal.get()!!
        d.time = epochDay * MILLIS_PER_DAY
        return formatter.format(d)
    }

    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        return calendarToEpochDay(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentMonthStartEpochDay(): Long {
        val cal = Calendar.getInstance()
        return calendarToEpochDay(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            1
        )
    }

    fun calendarToEpochDay(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
        val utc = utcCalendarLocal.get()!!.apply {
            clear()
            set(year, monthZeroBased, dayOfMonth, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utc.timeInMillis / MILLIS_PER_DAY
    }

    fun utcMillisToEpochDay(utcMillis: Long): Long {
        return utcMillis / MILLIS_PER_DAY
    }

    fun epochDayToUtcMillis(epochDay: Long): Long {
        return epochDay * MILLIS_PER_DAY
    }

    private fun formatYearMonth(year: Int, monthOneBased: Int): String {
        val sb = StringBuilder(7)
        if (year < 1000) {
            if (year < 10) sb.append("000")
            else if (year < 100) sb.append("00")
            else sb.append('0')
        }
        sb.append(year).append('-')
        if (monthOneBased < 10) sb.append('0')
        sb.append(monthOneBased)
        return sb.toString()
    }

    fun epochDayToYearMonth(epochDay: Long): String = cachedPut(yearMonthCache, epochDay) {
        val cal = utcCalendarLocal.get()!!.apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        formatYearMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun epochDayToYear(epochDay: Long): Long {
        val cal = utcCalendarLocal.get()!!.apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        return cal.get(Calendar.YEAR).toLong()
    }

    fun epochDayToDisplayDate(epochDay: Long): String = cachedPut(displayDateCache, epochDay) {
        formatEpochDay(epochDay, newUtcFormatter("dd MMM yyyy", activeLocale))
    }

    fun epochDayToShortDate(epochDay: Long): String = cachedPut(shortDateCache, epochDay) {
        formatEpochDay(epochDay, newUtcFormatter("dd MMM", activeLocale))
    }

    fun epochDayToIsoDate(epochDay: Long): String = cachedPut(isoDateCache, epochDay) {
        formatEpochDay(epochDay, isoDateFmtLocal.get()!!)
    }

    fun isoDateToEpochDay(iso: String): Long? {
        return try {
            val date = isoDateFmtLocal.get()!!.parse(iso.trim()) ?: return null
            date.time / MILLIS_PER_DAY
        } catch (_: Exception) {
            null
        }
    }

    fun currentYearMonth(): String = epochDayToYearMonth(todayEpochDay())

    fun currentYear(): Long = epochDayToYear(todayEpochDay())

    fun shiftYearMonth(yearMonth: String, deltaMonths: Int): String {
        val dashIdx = yearMonth.indexOf('-')
        val y = if (dashIdx > 0) yearMonth.substring(0, dashIdx).toIntOrNull() ?: currentYear().toInt() else currentYear().toInt()
        val m = if (dashIdx in 1 until yearMonth.length - 1) (yearMonth.substring(dashIdx + 1).toIntOrNull() ?: 1) - 1 else 0
        val cal = utcCalendarLocal.get()!!.apply {
            clear()
            set(y, m, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return formatYearMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun yearMonthToDisplay(yearMonth: String): String = cachedPut(yearMonthDisplayCache, yearMonth) {
        val dashIdx = yearMonth.indexOf('-')
        if (dashIdx <= 0 || dashIdx >= yearMonth.length - 1) return@cachedPut yearMonth
        val y = yearMonth.substring(0, dashIdx).toIntOrNull() ?: return@cachedPut yearMonth
        val m = (yearMonth.substring(dashIdx + 1).toIntOrNull() ?: 1) - 1
        val cal = utcCalendarLocal.get()!!.apply {
            clear()
            set(y, m, 1)
        }
        newUtcFormatter("MMMM yyyy", activeLocale).format(cal.time)
    }

    fun yearMonthStartEpochDay(yearMonth: String): Long {
        val dashIdx = yearMonth.indexOf('-')
        if (dashIdx <= 0 || dashIdx >= yearMonth.length - 1) return currentMonthStartEpochDay()
        val y = yearMonth.substring(0, dashIdx).toIntOrNull() ?: return currentMonthStartEpochDay()
        val m = ((yearMonth.substring(dashIdx + 1).toIntOrNull() ?: 1) - 1).coerceIn(0, 11)
        return calendarToEpochDay(y, m, 1)
    }

    fun formatMoney(amount: Double, showSign: Boolean = false): String {
        val absFormatted = formatGroupedNumber(amount, 2)
        val sym = currencySymbol
        return when {
            amount < 0 && absFormatted != "0" -> "-$sym $absFormatted"
            showSign && amount > 0 && absFormatted != "0" -> "+$sym $absFormatted"
            else -> "$sym $absFormatted"
        }
    }

    fun formatMealCount(count: Double): String {
        val absFormatted = formatGroupedNumber(count, 1)
        return if (count < 0 && absFormatted != "0") "-$absFormatted" else absFormatted
    }
}
