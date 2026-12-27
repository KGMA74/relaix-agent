package io.github.kgma74.relaix.ui.settings

import io.github.kgma74.relaix.ui.home.zoneOf
import smsgateway.v1.Device
import java.time.ZonedDateTime
import java.util.Locale

/*
 * The rules in a few words, so a setting can be read without opening it.
 */

internal val DAY_NAMES = listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")

/** "Burkina Faso" for "BF". */
internal fun countryName(code: String): String =
    Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.FRENCH).ifBlank { code }

internal fun clock(minutes: Int): String = "%02d:%02d".format((minutes / 60) % 24, minutes % 60)

private fun spokenHour(minutes: Int): String {
    val h = (minutes / 60) % 24
    val m = minutes % 60
    return if (m == 0) "$h h" else "$h h %02d".format(m)
}

internal fun daysSummary(days: Collection<Int>): String {
    val sorted = days.toSortedSet()
    if (sorted.isEmpty() || sorted.size == 7) return "Tous les jours"
    val names = sorted.map { DAY_NAMES[it - 1] }
    val consecutive = sorted.last() - sorted.first() == sorted.size - 1
    val text = when {
        names.size == 1 -> names[0]
        names.size == 2 -> "${names[0]} et ${names[1]}"
        consecutive -> "${names.first()} à ${names.last()}"
        else -> names.dropLast(1).joinToString(", ") + " et " + names.last()
    }
    return text.replaceFirstChar(Char::uppercase)
}

fun hoursSummary(windows: List<Device.TimeWindow>): String {
    if (windows.isEmpty()) return "À toute heure"
    val w = windows.first()
    val hours = if (w.startMinute == 0 && w.endMinute % 1440 == 0) "toute la journée" else "${spokenHour(w.startMinute)} à ${spokenHour(w.endMinute)}"
    val first = "${daysSummary(w.daysList)}, $hours"
    return when (windows.size) {
        1 -> first
        2 -> "$first, et une autre plage"
        else -> "$first, et ${windows.size - 1} autres plages"
    }
}

fun recipientsSummary(rules: Device.AcceptRules): String {
    val names = rules.countriesList.map(::countryName)
    val countries = when {
        names.isEmpty() -> if (rules.recipientPattern.isBlank()) "Tous les numéros" else "Tous les pays"
        names.size <= 2 -> names.joinToString(", ")
        else -> "${names.size} pays"
    }
    return if (rules.recipientPattern.isBlank()) countries else "$countries, avec un motif"
}

fun limitsSummary(limits: Device.SendLimits): String = listOfNotNull(
    limits.perHour.takeIf { it > 0 }?.let { "$it par heure" },
    limits.perDay.takeIf { it > 0 }?.let { "$it par jour" },
).joinToString(", ").ifEmpty { "Sans limite" }

/** Whether [now] falls inside the availability: the server's reading (policy.go, Open). */
fun isOpen(a: Device.Availability, now: ZonedDateTime): Boolean {
    if (a.windowsList.isEmpty()) return true
    val t = now.withZoneSameInstant(zoneOf(a.timeZone))
    val minute = t.hour * 60 + t.minute
    val today = t.dayOfWeek.value
    val yesterday = if (today == 1) 7 else today - 1
    fun Device.TimeWindow.on(day: Int) = daysList.isEmpty() || day in daysList
    return a.windowsList.any { w ->
        when {
            w.startMinute == 0 && w.endMinute == 0 -> w.on(today)
            w.endMinute > w.startMinute -> w.on(today) && minute >= w.startMinute && minute < w.endMinute
            // Past midnight: the evening belongs to the day it starts on.
            else -> (w.on(today) && minute >= w.startMinute) || (w.on(yesterday) && minute < w.endMinute)
        }
    }
}
