package com.jdmakes.yolker.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DatedMediaSection(
    val key: String,
    val title: String,
    val items: List<ScannedMediaFile>,
)

object ArrivalDateGrouper {
    private const val UNKNOWN_KEY = "unknown"
    private const val UNKNOWN_TITLE = "Unknown date"

    fun groupByArrivalDate(
        items: List<ScannedMediaFile>,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): List<DatedMediaSection> {
        if (items.isEmpty()) return emptyList()

        val nowCal = Calendar.getInstance(timeZone, locale).apply { timeInMillis = nowMs }
        val yesterdayCal = Calendar.getInstance(timeZone, locale).apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        val displayDateFormat = SimpleDateFormat("MMM d, yyyy", locale).apply { this.timeZone = timeZone }

        val buckets = LinkedHashMap<String, Bucket>()
        for (item in items) {
            val timestamp = item.lastModifiedMs
            if (timestamp <= 0L) {
                val bucket = buckets.getOrPut(UNKNOWN_KEY) {
                    Bucket(key = UNKNOWN_KEY, title = UNKNOWN_TITLE, sortStamp = Long.MIN_VALUE)
                }
                bucket.items.add(item)
                continue
            }

            val itemCal = Calendar.getInstance(timeZone, locale).apply { timeInMillis = timestamp }
            val date = Date(timestamp)
            val key = dayKeyFormat.format(date)
            val title = when {
                isSameDay(itemCal, nowCal) -> "Today"
                isSameDay(itemCal, yesterdayCal) -> "Yesterday"
                else -> displayDateFormat.format(date)
            }
            val bucket = buckets.getOrPut(key) {
                Bucket(key = key, title = title, sortStamp = dayStartMs(itemCal))
            }
            bucket.items.add(item)
        }

        return buckets.values
            .sortedWith(compareByDescending<Bucket> { it.sortStamp })
            .map { bucket ->
                DatedMediaSection(
                    key = bucket.key,
                    title = bucket.title,
                    items = bucket.items.sortedWith(
                        compareByDescending<ScannedMediaFile> { it.lastModifiedMs }
                            .thenBy { it.displayName },
                    ),
                )
            }
    }

    fun formatTimeOfDay(
        timestampMs: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        if (timestampMs <= 0L) return ""
        val formatter = SimpleDateFormat("h:mm a", locale).apply { this.timeZone = timeZone }
        return formatter.format(Date(timestampMs))
    }

    fun formatDurationMmSs(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%d:%02d", minutes, seconds)
    }

    fun formatFileSize(sizeBytes: Long): String {
        if (sizeBytes <= 0L) return "0 B"
        return when {
            sizeBytes < 1024L -> "$sizeBytes B"
            sizeBytes < 1024L * 1024L -> "${sizeBytes / 1024L} KB"
            else -> String.format(Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0))
        }
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun dayStartMs(cal: Calendar): Long {
        val copy = cal.clone() as Calendar
        copy.set(Calendar.HOUR_OF_DAY, 0)
        copy.set(Calendar.MINUTE, 0)
        copy.set(Calendar.SECOND, 0)
        copy.set(Calendar.MILLISECOND, 0)
        return copy.timeInMillis
    }

    private class Bucket(
        val key: String,
        val title: String,
        val sortStamp: Long,
        val items: MutableList<ScannedMediaFile> = ArrayList(),
    )
}
