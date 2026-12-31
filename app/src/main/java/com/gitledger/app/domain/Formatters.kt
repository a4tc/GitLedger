package com.gitledger.app.domain

import java.math.BigInteger
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {

    private val idLocale = Locale("id", "ID")
    private val fullDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", idLocale)
    private val shortDateFmt = DateTimeFormatter.ofPattern("d MMM", idLocale)
    private val monthYearFmt = DateTimeFormatter.ofPattern("MMMM yyyy", idLocale)
    private val numberFmt = ThreadLocal.withInitial { NumberFormat.getNumberInstance(idLocale) }

    private fun absNumber(amount: Long): String {
        val nf = numberFmt.get() ?: NumberFormat.getNumberInstance(idLocale)
        return if (amount == Long.MIN_VALUE) {
            nf.format(BigInteger.valueOf(amount).abs())
        } else {
            nf.format(kotlin.math.abs(amount))
        }
    }

    fun rupiah(amount: Long, showSign: Boolean = false): String {
        val formatted = absNumber(amount)
        return when {
            amount < 0L -> "-Rp $formatted"
            showSign && amount > 0L -> "+Rp $formatted"
            else -> "Rp $formatted"
        }
    }

    fun rupiahNumber(amount: Long, includeDecimals: Boolean = true): String {
        val formatted = absNumber(amount)
        return if (includeDecimals) "$formatted,00" else formatted
    }

    fun rupiahSpaced(amount: Long, showSign: Boolean = false): String {
        val formatted = absNumber(amount)
        return when {
            amount < 0L -> "– Rp $formatted"
            showSign && amount > 0L -> "+ Rp $formatted"
            else -> "Rp $formatted"
        }
    }

    private val minEpoch = LocalDate.MIN.toEpochDay()
    private val maxEpoch = LocalDate.MAX.toEpochDay()

    fun fullDate(epochDay: Long): String {
        val clamped = epochDay.coerceIn(minEpoch, maxEpoch)
        return LocalDate.ofEpochDay(clamped).format(fullDateFmt)
    }

    fun shortDate(epochDay: Long): String {
        val clamped = epochDay.coerceIn(minEpoch, maxEpoch)
        return LocalDate.ofEpochDay(clamped).format(shortDateFmt)
    }

    fun monthYearUpper(year: Int, month: Int): String {
        val safeMonth = month.coerceIn(1, 12)
        return LocalDate.of(year.coerceIn(2000, 2100), safeMonth, 1)
            .format(monthYearFmt)
            .uppercase(idLocale)
    }

    fun relativeDay(epochDay: Long, todayEpochDay: Long): String {
        return when (epochDay) {
            todayEpochDay -> "hari ini"
            todayEpochDay - 1L -> "kemarin"
            else -> shortDate(epochDay)
        }
    }

    fun weekdayInitialId(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "S"
        DayOfWeek.TUESDAY -> "S"
        DayOfWeek.WEDNESDAY -> "R"
        DayOfWeek.THURSDAY -> "K"
        DayOfWeek.FRIDAY -> "J"
        DayOfWeek.SATURDAY -> "S"
        DayOfWeek.SUNDAY -> "M"
    }

    fun snapshotHash(snapshot: LedgerSnapshot): String {
        var h = 2166136261L
        fun mix(v: Long) {
            h = (h xor v) * 16777619L
            h = h and 0xFFFFFFFFL
        }
        mix(snapshot.vaults.size.toLong())
        mix(snapshot.transactions.size.toLong())
        mix(snapshot.debts.size.toLong())
        mix(snapshot.payments.size.toLong())
        snapshot.transactions.forEach { mix(it.amount xor it.dateEpochDay) }
        snapshot.vaults.forEach { mix(it.openingBalance) }
        return h.toString(16).padStart(6, '0').takeLast(6)
    }
}
