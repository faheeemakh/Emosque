package com.example.util

import com.example.data.PrayerTimes
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class PrayerSlot(
    val name: String,
    val time: String,
    val isNext: Boolean = false,
    val isJummah: Boolean = false,
)

object PrayerTimeHelper {

    fun nextPrayer(prayerTimes: PrayerTimes, now: Calendar = Calendar.getInstance()): Pair<String, String> {
        val slots = buildSchedule(prayerTimes, now)
        val upcoming = slots.firstOrNull { it.isNext }
        return if (upcoming != null) {
            upcoming.name to upcoming.time
        } else {
            "Fajr" to prayerTimes.fajr
        }
    }

    fun buildSchedule(prayerTimes: PrayerTimes, now: Calendar = Calendar.getInstance()): List<PrayerSlot> {
        val isFriday = now.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)

        val dailyEntries = listOf(
            "Fajr" to prayerTimes.fajr,
            (if (isFriday) "Jummah" else "Dhuhr") to (if (isFriday) prayerTimes.jummah else prayerTimes.dhuhr),
            "Asr" to prayerTimes.asr,
            "Maghrib" to prayerTimes.maghrib,
            "Isha" to prayerTimes.isha,
        )

        var foundNext = false
        val dailySlots = dailyEntries.map { (label, timeStr) ->
            val minutes = parseMinutes(timeStr)
            val isNext = if (!foundNext && minutes != null && minutes >= currentMinutes) {
                foundNext = true
                true
            } else {
                false
            }
            PrayerSlot(
                name = label,
                time = timeStr,
                isNext = isNext,
                isJummah = label == "Jummah",
            )
        }.let { list ->
            if (!foundNext && list.isNotEmpty()) {
                list.mapIndexed { idx, slot -> if (idx == 0) slot.copy(isNext = true) else slot }
            } else {
                list
            }
        }

        // Always show Jummah explicitly in the 6-slot card grid
        return if (isFriday) {
            listOf(
                dailySlots[0],
                PrayerSlot(name = "Dhuhr", time = prayerTimes.dhuhr),
                dailySlots[2],
                dailySlots[3],
                dailySlots[4],
                PrayerSlot(name = "Jummah", time = prayerTimes.jummah, isNext = dailySlots[1].isNext, isJummah = true),
            )
        } else {
            dailySlots + PrayerSlot(name = "Jummah", time = prayerTimes.jummah, isJummah = true)
        }
    }

    private val monthDayFormat: ThreadLocal<SimpleDateFormat> = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM d", Locale.US)
    }

    /**
     * Fast zero-allocation parser supporting "5:30 AM", "01:15 PM", "13:15", "7:05 pm".
     */
    private fun parseMinutes(raw: String): Int? {
        val len = raw.length
        var start = 0
        var end = len
        while (start < end && raw[start].isWhitespace()) start++
        while (end > start && raw[end - 1].isWhitespace()) end--
        if (end - start < 4) return null

        // Parse hour
        var i = start
        var hour = 0
        var hourDigits = 0
        while (i < end && raw[i] in '0'..'9') {
            hour = hour * 10 + (raw[i] - '0')
            hourDigits++
            i++
        }
        if (hourDigits !in 1..2 || i >= end || raw[i] != ':') return null
        i++

        // Parse minute
        var minute = 0
        var minuteDigits = 0
        while (i < end && raw[i] in '0'..'9') {
            minute = minute * 10 + (raw[i] - '0')
            minuteDigits++
            i++
        }
        if (minuteDigits != 2 || minute !in 0..59) return null

        while (i < end && raw[i].isWhitespace()) i++

        if (i == end) {
            return if (hour in 0..23) hour * 60 + minute else null
        }

        if (end - i == 2 && (raw[i + 1] == 'M' || raw[i + 1] == 'm')) {
            val meridiem = raw[i].uppercaseChar()
            if (hour !in 1..12) return null
            val h24 = when (meridiem) {
                'A' -> if (hour == 12) 0 else hour
                'P' -> if (hour == 12) 12 else hour + 12
                else -> return null
            }
            return h24 * 60 + minute
        }
        return null
    }

    fun formatRelativeTime(epochMillis: Long?): String {
        if (epochMillis == null || epochMillis <= 0L) return "Just now"
        val diffMs = (System.currentTimeMillis() - epochMillis).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days < 7 -> "${days}d ago"
            else -> monthDayFormat.get()?.format(epochMillis) ?: "Earlier"
        }
    }
}
