package com.gitledger.app.domain

import java.math.BigInteger
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {

    private val idLocale = Locale("id", "ID")
    private val fullDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", idLocale)
    private val shortDateFmt = DateTimeFormatter.ofPattern("d MMM", idLocale)

    fun rupiah(amount: Long, showSign: Boolean = false): String {
        val nf = NumberFormat.getNumberInstance(idLocale)
        val formatted = nf.format(BigInteger.valueOf(amount).abs())
        return when {
            amount < 0L -> "-Rp $formatted"
            showSign && amount > 0L -> "+Rp $formatted"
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
}
