package io.github.feimao999.jotlite.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object TimeFormatters {
    private val dateTimeFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val shortTodayFmt = DateTimeFormatter.ofPattern("HH:mm")
    private val shortYearFmt = DateTimeFormatter.ofPattern("MM-dd HH:mm")

    fun formatFull(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val zdt = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
        return dateTimeFmt.format(zdt)
    }

    fun formatCompact(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val zone = ZoneId.systemDefault()
        val zdt = Instant.ofEpochMilli(epochMs).atZone(zone)
        val today = LocalDate.now(zone)
        return when {
            zdt.toLocalDate() == today -> shortTodayFmt.format(zdt)
            zdt.year == today.year -> shortYearFmt.format(zdt)
            else -> dateTimeFmt.format(zdt)
        }
    }
}
