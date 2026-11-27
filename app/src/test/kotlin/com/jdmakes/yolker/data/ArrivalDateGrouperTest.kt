package com.jdmakes.yolker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class ArrivalDateGrouperTest {
    private val utc = TimeZone.getTimeZone("UTC")

    private fun utcMs(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(utc, Locale.US).apply {
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun fakeMedia(name: String, modifiedMs: Long) = ScannedMediaFile(
        uri = "content://test/$name",
        displayName = name,
        mimeType = "audio/ogg",
        sizeBytes = 1024L,
        lastModifiedMs = modifiedMs,
        kind = MediaKind.Audio,
    )

    @Test
    fun `groups into Today Yesterday formatted date and Unknown date newest first`() {
        val nowMs = utcMs(2026, Calendar.NOVEMBER, 27, 18, 0)
        val items = listOf(
            fakeMedia("old.opus", utcMs(2026, Calendar.NOVEMBER, 20, 9, 15)),
            fakeMedia("today_early.opus", utcMs(2026, Calendar.NOVEMBER, 27, 8, 0)),
            fakeMedia("unknown.opus", 0L),
            fakeMedia("yesterday.opus", utcMs(2026, Calendar.NOVEMBER, 26, 22, 30)),
            fakeMedia("today_late.opus", utcMs(2026, Calendar.NOVEMBER, 27, 17, 45)),
        )

        val sections = ArrivalDateGrouper.groupByArrivalDate(
            items = items,
            nowMs = nowMs,
            timeZone = utc,
            locale = Locale.US,
        )

        assertEquals(listOf("Today", "Yesterday", "Nov 20, 2026", "Unknown date"), sections.map { it.title })
        assertEquals(listOf("today_late.opus", "today_early.opus"), sections[0].items.map { it.displayName })
        assertEquals(listOf("yesterday.opus"), sections[1].items.map { it.displayName })
        assertEquals(listOf("old.opus"), sections[2].items.map { it.displayName })
        assertEquals(listOf("unknown.opus"), sections[3].items.map { it.displayName })
    }

    @Test
    fun `handles empty input and duration formatting cleanly`() {
        assertTrue(ArrivalDateGrouper.groupByArrivalDate(emptyList()).isEmpty())
        assertEquals("0:00", ArrivalDateGrouper.formatDurationMmSs(0L))
        assertEquals("0:09", ArrivalDateGrouper.formatDurationMmSs(9_400L))
        assertEquals("2:05", ArrivalDateGrouper.formatDurationMmSs(125_000L))
        assertEquals("512 B", ArrivalDateGrouper.formatFileSize(512L))
        assertEquals("42 KB", ArrivalDateGrouper.formatFileSize(43_008L))
    }
}
