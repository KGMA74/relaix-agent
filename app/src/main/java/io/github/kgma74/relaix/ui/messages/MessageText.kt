package io.github.kgma74.relaix.ui.messages

import android.telephony.PhoneNumberUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.kgma74.relaix.jobs.JobRecord
import io.github.kgma74.relaix.jobs.JobState
import io.github.kgma74.relaix.ui.theme.LocalStatusColors
import smsgateway.v1.Device
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "+226 70 00 12 34". A USSD code is never written down: it may carry a PIN. */
internal fun recipientText(job: JobRecord): String = when {
    job.recipient.isBlank() -> "Code USSD"
    else -> PhoneNumberUtils.formatNumber(job.recipient, Locale.getDefault().country.ifBlank { "BF" }) ?: job.recipient
}

internal fun stateText(state: JobState): String = when (state) {
    JobState.ACCEPTED, JobState.SENDING -> "En cours"
    JobState.SENT -> "Envoyé"
    JobState.DELIVERED -> "Délivré"
    JobState.FAILED -> "Échoué"
    JobState.CANCELLED -> "Annulé"
}

@Composable
internal fun stateColor(state: JobState): Color {
    val status = LocalStatusColors.current
    return when (state) {
        JobState.SENT, JobState.DELIVERED -> status.ok
        JobState.FAILED -> status.bad
        // Cancelled is a decision, not a fault.
        JobState.ACCEPTED, JobState.SENDING, JobState.CANCELLED -> status.waiting
    }
}

internal fun simName(sim: Device.SimInfo): String =
    sim.carrier.ifBlank { sim.displayName }.ifBlank { "SIM ${sim.slotIndex + 1}" }

/** Under the number: why it failed, else the SIM and what it cost. */
internal fun messageDetail(job: JobRecord, sims: List<Device.SimInfo>): String {
    if (job.status == JobState.FAILED) return failureText(job.errorCode)
    val sim = when {
        job.subscriptionId <= 0 -> sims.singleOrNull()?.let(::simName)
        sims.isEmpty() -> null
        else -> sims.firstOrNull { it.subscriptionId == job.subscriptionId }?.let(::simName) ?: "SIM retirée"
    }
    return listOfNotNull(sim, job.partsSent.takeIf { it > 1 }?.let { "$it SMS" }).joinToString(", ")
}

/** The platform's codes (SmsSender, UssdRunner) in words that say what to look at. */
internal fun failureText(code: String): String = when (code) {
    "GENERIC_FAILURE" -> "Refusé par le réseau : vérifiez le crédit"
    "NO_SERVICE", "NO_TELEPHONY" -> "Pas de réseau à ce moment-là"
    "RADIO_OFF" -> "Le téléphone était en mode avion"
    "LIMIT_EXCEEDED" -> "Trop de SMS d'un coup pour Android"
    "SHORT_CODE_NOT_ALLOWED" -> "Numéro court non autorisé"
    "NULL_PDU" -> "Message illisible pour le réseau"
    "EXPIRED" -> "Arrivé trop tard, non envoyé"
    "PERMISSION_DENIED", "SecurityException" -> "Autorisation manquante"
    "PIN_REFUSED" -> "Code non autorisé sur ce téléphone"
    "USSD_ACCESSIBILITY_REQUIRED", "USSD_ACCESSIBILITY_DISABLED" -> "La réponse aux menus est désactivée"
    "TIMEOUT", "USSD_MENU_TIMEOUT" -> "Le réseau n'a pas répondu"
    "USSD_MENU_BUSY" -> "Un autre code était en cours"
    "USSD_MENU_ABORTED", "USSD_MENU_UNANSWERED" -> "Le menu s'est fermé avant la fin"
    "USSD_FAILED", "USSD_SERVICE_UNAVAILABLE" -> "Code refusé par le réseau"
    "" -> "Raison inconnue"
    else -> "Refusé par le téléphone"
}

private val HOUR = DateTimeFormatter.ofPattern("HH:mm")
private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
private val FULL = DateTimeFormatter.ofPattern("d MMMM, HH:mm:ss", Locale.FRENCH)

private fun at(millis: Long, zone: ZoneId) = Instant.ofEpochMilli(millis).atZone(zone)

internal fun JobRecord.lastMillis(): Long = completedAtMillis ?: receivedAtMillis

internal fun hourText(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String = HOUR.format(at(millis, zone))

internal fun fullTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String = FULL.format(at(millis, zone))

/** On the home screen: how long ago, while that is the shorter way to say it. */
internal fun agoText(millis: Long, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
    val minutes = (now - millis) / 60_000
    val days = at(now, zone).toLocalDate().toEpochDay() - at(millis, zone).toLocalDate().toEpochDay()
    return when {
        minutes < 1 -> "à l'instant"
        minutes < 60 -> "il y a $minutes min"
        days == 0L -> hourText(millis, zone)
        days == 1L -> "hier"
        else -> "il y a $days jours"
    }
}

internal fun dayText(day: LocalDate, today: LocalDate = LocalDate.now()): String = when (day) {
    today -> "Aujourd'hui"
    today.minusDays(1) -> "Hier"
    else -> DAY.format(day).replaceFirstChar(Char::uppercase)
}

/** Newest day first, the order the ledger is read in. */
internal fun byDay(jobs: List<JobRecord>, zone: ZoneId = ZoneId.systemDefault()): Map<LocalDate, List<JobRecord>> =
    jobs.groupBy { at(it.receivedAtMillis, zone).toLocalDate() }
