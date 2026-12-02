package com.example.classschedulereminder.ui

import com.example.classschedulereminder.data.ClassEntity
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val allDayNames = listOf(
    "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
)

fun dayName(day: Int): String = allDayNames[day - 1]

// "13:00" -> "1:00 PM"
fun formatTime12(time: String): String =
    LocalTime.parse(time).format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))

data class NextClassInfo(
    val item: ClassEntity,
    val minutesAway: Long,
    val isToday: Boolean
)

// Finds the class that starts soonest after "now", looking up to a week ahead.
fun findNextClass(classes: List<ClassEntity>, now: LocalDateTime): NextClassInfo? {
    var best: NextClassInfo? = null
    for (c in classes) {
        val daysAhead = ((c.dayOfWeek - now.dayOfWeek.value + 7) % 7).toLong()
        var start = now.toLocalDate().plusDays(daysAhead).atTime(LocalTime.parse(c.startTime))
        if (start.isBefore(now)) start = start.plusDays(7)
        val mins = Duration.between(now, start).toMinutes()
        if (best == null || mins < best.minutesAway) {
            best = NextClassInfo(c, mins, start.toLocalDate() == now.toLocalDate())
        }
    }
    return best
}

fun countdownText(info: NextClassInfo): String {
    val m = info.minutesAway
    return when {
        m < 1 -> "Starting now"
        m < 60 -> "Starts in $m min"
        m < 24 * 60 -> "Starts in ${m / 60} h ${m % 60} min"
        else -> "Starts in ${m / (24 * 60)} d ${(m % (24 * 60)) / 60} h"
    }
}

// Short form for the widget: "24 min", "2h 5m", "3d 4h"
fun shortCountdown(info: NextClassInfo): String {
    val m = info.minutesAway
    return when {
        m < 1 -> "Now"
        m < 60 -> "$m min"
        m < 24 * 60 -> "${m / 60}h ${m % 60}m"
        else -> "${m / (24 * 60)}d ${(m % (24 * 60)) / 60}h"
    }
}