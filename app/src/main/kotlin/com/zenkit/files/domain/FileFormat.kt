package com.zenkit.files.domain

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

object FileSizeFormat {
    private val units = arrayOf("KB", "MB", "GB", "TB", "PB")

    fun format(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        var value = bytes.toDouble() / 1024.0
        var unit = 0
        while (unit < units.lastIndex && value >= 1023.95) {
            value /= 1024.0
            unit++
        }
        return String.format(Locale.ROOT, "%.1f %s", value, units[unit])
    }
}

object FileTimeFormat {
    private const val UNKNOWN = "未知"

    fun format(timestampMillis: Long, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        if (timestampMillis <= 0L) return UNKNOWN
        val time = Instant.ofEpochMilli(timestampMillis).atZone(zone)
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val clock = "%02d:%02d".format(Locale.ROOT, time.hour, time.minute)
        val dayDiff = ChronoUnit.DAYS.between(time.toLocalDate(), now.toLocalDate())
        return when {
            dayDiff == 0L -> "今天 $clock"
            dayDiff == 1L -> "昨天 $clock"
            time.year == now.year -> "${time.monthValue}月${time.dayOfMonth}日 $clock"
            else -> "${time.year}年${time.monthValue}月${time.dayOfMonth}日 $clock"
        }
    }

    fun formatFull(timestampMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        if (timestampMillis <= 0L) return UNKNOWN
        val time = Instant.ofEpochMilli(timestampMillis).atZone(zone)
        return "%d年%d月%d日 %02d:%02d:%02d".format(
            Locale.ROOT,
            time.year,
            time.monthValue,
            time.dayOfMonth,
            time.hour,
            time.minute,
            time.second,
        )
    }
}
