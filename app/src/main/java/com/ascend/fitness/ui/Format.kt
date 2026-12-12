package com.ascend.fitness.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object Fmt {
    const val KG_PER_LB = 0.45359237

    fun weight(kg: Double?, lbs: Boolean, withUnit: Boolean = true): String {
        if (kg == null) return "—"
        val v = if (lbs) kg / KG_PER_LB else kg
        val s = num(v)
        return if (withUnit) "$s ${if (lbs) "lb" else "kg"}" else s
    }

    fun toKg(input: Double, lbs: Boolean): Double = if (lbs) input * KG_PER_LB else input
    fun fromKg(kg: Double, lbs: Boolean): Double = if (lbs) kg / KG_PER_LB else kg
    fun unit(lbs: Boolean) = if (lbs) "lb" else "kg"

    /** Up to one decimal, trailing zero dropped. */
    fun num(v: Double): String {
        val r = (v * 10).roundToInt() / 10.0
        return if (abs(r - r.toLong()) < 1e-9) r.toLong().toString() else String.format(Locale.US, "%.1f", r)
    }

    fun sets(v: Double): String = num(v)

    fun duration(sec: Int?): String {
        if (sec == null || sec <= 0) return "—"
        val m = sec / 60; val s = sec % 60
        return if (m > 0) "%d:%02d".format(m, s) else "${s}s"
    }

    fun elapsed(fromMs: Long, toMs: Long): String {
        val total = ((toMs - fromMs) / 1000).coerceAtLeast(0)
        val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    /** Human length of a finished session, e.g. "1h 10m" or "48 min". */
    fun length(fromMs: Long, toMs: Long): String {
        val min = ((toMs - fromMs) / 60_000).coerceAtLeast(0)
        return if (min >= 60) "${min / 60}h ${min % 60}m" else "$min min"
    }

    private val dateFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
    private val dateYearFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    fun date(ms: Long): String {
        val d = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
        return if (d.year == LocalDate.now().year) dateFmt.format(d) else dateYearFmt.format(d)
    }

    fun time(ms: Long): String = timeFmt.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

    fun ago(ms: Long?, now: Long = System.currentTimeMillis()): String {
        if (ms == null) return "never"
        val zone = ZoneId.systemDefault()
        val days = ChronoUnit.DAYS.between(
            Instant.ofEpochMilli(ms).atZone(zone).toLocalDate(),
            Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
        )
        return when {
            days <= 0L -> "today"
            days == 1L -> "yesterday"
            days < 7 -> "$days days ago"
            days < 30 -> "${days / 7}w ago"
            else -> date(ms)
        }
    }

    fun xp(v: Long): String = String.format(Locale.US, "%,d", v)

    fun parseDouble(s: String): Double? = s.replace(',', '.').trim().toDoubleOrNull()
}
