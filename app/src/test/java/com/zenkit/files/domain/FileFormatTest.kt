package com.zenkit.files.domain

import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class FileFormatTest {

    @Test
    fun sizeUsesBinaryUnitsWithOneDecimal() {
        assertEquals("0 B", FileSizeFormat.format(0))
        assertEquals("0 B", FileSizeFormat.format(-5))
        assertEquals("512 B", FileSizeFormat.format(512))
        assertEquals("1023 B", FileSizeFormat.format(1023))
        assertEquals("1.0 KB", FileSizeFormat.format(1024))
        assertEquals("1.5 KB", FileSizeFormat.format(1536))
        assertEquals("1.0 MB", FileSizeFormat.format(1024L * 1024))
        assertEquals("1.0 MB", FileSizeFormat.format(1024L * 1024 - 1))
        assertEquals("23.4 MB", FileSizeFormat.format((23.4 * 1024 * 1024).toLong()))
        assertEquals("2.0 GB", FileSizeFormat.format(2L * 1024 * 1024 * 1024))
        assertEquals("1.5 TB", FileSizeFormat.format((1.5 * 1024 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun storageStatsDerivesUsedAndRatio() {
        val stats = StorageStats(totalBytes = 1000, availableBytes = 250)
        assertEquals(750, stats.usedBytes)
        assertEquals(0.75f, stats.usedRatio)
        assertEquals(0f, StorageStats(0, 0).usedRatio)
        assertEquals(0L, StorageStats(100, 200).usedBytes)
    }

    private val zone = ZoneId.of("Asia/Shanghai")
    private fun millis(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0): Long =
        LocalDateTime.of(y, mo, d, h, mi, s).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun relativeTimeLabelsTodayYesterdayThisYearAndEarlier() {
        val now = millis(2026, 12, 28, 15, 0)
        assertEquals("今天 09:05", FileTimeFormat.format(millis(2026, 12, 28, 9, 5), now, zone))
        assertEquals("昨天 23:59", FileTimeFormat.format(millis(2026, 12, 27, 23, 59), now, zone))
        assertEquals("3月5日 08:00", FileTimeFormat.format(millis(2026, 3, 5, 8, 0), now, zone))
        assertEquals("2025年12月31日 23:00", FileTimeFormat.format(millis(2025, 12, 31, 23, 0), now, zone))
        assertEquals("未知", FileTimeFormat.format(0L, now, zone))
    }

    @Test
    fun yesterdayAcrossYearBoundaryIsStillYesterday() {
        val now = millis(2026, 1, 1, 0, 10)
        assertEquals("昨天 23:50", FileTimeFormat.format(millis(2025, 12, 31, 23, 50), now, zone))
    }

    @Test
    fun fullFormatIncludesSeconds() {
        assertEquals("2026年12月28日 15:00:09", FileTimeFormat.formatFull(millis(2026, 12, 28, 15, 0, 9), zone))
        assertEquals("未知", FileTimeFormat.formatFull(0L, zone))
    }
}
