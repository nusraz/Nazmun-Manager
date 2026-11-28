package com.example.util

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object DateUtils {
    private const val MILLIS_PER_DAY = 86_400_000L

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
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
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

    fun epochDayToYearMonth(epochDay: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", y, m)
    }

    fun epochDayToYear(epochDay: Long): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        return cal.get(Calendar.YEAR).toLong()
    }

    fun epochDayToDisplayDate(epochDay: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(epochDay * MILLIS_PER_DAY))
    }

    fun epochDayToShortDate(epochDay: Long): String {
        val fmt = SimpleDateFormat("dd MMM", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(epochDay * MILLIS_PER_DAY))
    }

    fun epochDayToIsoDate(epochDay: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(epochDay * MILLIS_PER_DAY))
    }

    fun isoDateToEpochDay(iso: String): Long? {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            val date = fmt.parse(iso.trim()) ?: return null
            date.time / MILLIS_PER_DAY
        } catch (_: Exception) {
            null
        }
    }

    fun currentYearMonth(): String = epochDayToYearMonth(todayEpochDay())

    fun currentYear(): Long = epochDayToYear(todayEpochDay())

    fun shiftYearMonth(yearMonth: String, deltaMonths: Int): String {
        val parts = yearMonth.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: currentYear().toInt()
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    fun yearMonthToDisplay(yearMonth: String): String {
        val parts = yearMonth.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: return yearMonth
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m, 1)
        }
        val fmt = SimpleDateFormat("MMMM yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(cal.time)
    }

    fun formatMoney(amount: Double, showSign: Boolean = false): String {
        val df = DecimalFormat("#,##0.##")
        val absFormatted = df.format(abs(amount))
        return when {
            amount < 0 -> "-৳ $absFormatted"
            showSign && amount > 0 -> "+৳ $absFormatted"
            else -> "৳ $absFormatted"
        }
    }

    fun formatMealCount(count: Double): String {
        val df = DecimalFormat("#,##0.#")
        return df.format(count)
    }
}
