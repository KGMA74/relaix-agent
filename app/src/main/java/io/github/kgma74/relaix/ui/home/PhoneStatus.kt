package io.github.kgma74.relaix.ui.home

import io.github.kgma74.relaix.connect.ConnectionState
import io.github.kgma74.relaix.health.BatteryState
import io.github.kgma74.relaix.ui.settings.hoursSummary
import io.github.kgma74.relaix.ui.settings.isOpen
import smsgateway.v1.Device
import java.time.ZoneId
import java.time.ZonedDateTime

/** What the person can do about it from here. */
enum class Remedy { ALLOW_SMS, ALLOW_PHONE, LINK_AGAIN }

/**
 * Whether this phone sends, as the screen says it: one sentence, what to know
 * next, and at most one thing to do.
 */
data class PhoneStatus(
    val title: String,
    val detail: String,
    /** The phone can send. */
    val ready: Boolean,
    /** The stream to the server is open. */
    val reachable: Boolean,
    /** Something is wrong, as opposed to under way or as decided. */
    val fault: Boolean = false,
    val remedy: Remedy? = null,
)

/**
 * The gateway's own checks (hub.go), in the order a person can act on them: a
 * missing permission is said before the signal it hides.
 */
fun phoneStatus(
    connection: ConnectionState,
    health: Device.DeviceHealth?,
    smsAllowed: Boolean,
    phoneAllowed: Boolean,
    policy: Device.DevicePolicy?,
    inFlight: Int,
    sentToday: Int,
    now: ZonedDateTime = ZonedDateTime.now(),
): PhoneStatus {
    val reachable = connection is ConnectionState.Connected
    fun stopped(title: String, detail: String, remedy: Remedy? = null) =
        PhoneStatus(title, detail, ready = false, reachable = reachable, fault = true, remedy = remedy)

    when {
        connection is ConnectionState.Refused -> return stopped(
            "Ce téléphone n'est plus relié",
            "Le serveur ne le reconnaît plus : il a été retiré, ou relié ailleurs.",
            Remedy.LINK_AGAIN,
        )
        !smsAllowed -> return stopped(
            "Pas prêt : il manque une autorisation",
            "Relaix ne peut pas encore envoyer de SMS.",
            Remedy.ALLOW_SMS,
        )
        !phoneAllowed -> return stopped(
            "Pas prêt : il manque une autorisation",
            "Relaix ne voit ni le réseau, ni les cartes SIM.",
            Remedy.ALLOW_PHONE,
        )
    }
    if (health == null) return PhoneStatus("Un instant", "Lecture de l'état du téléphone.", ready = true, reachable = reachable)

    val battery = BatteryState.of(health.batteryLevel, health.isCharging)
    when {
        !health.simReady -> return stopped("Pas prêt : aucune carte SIM", "Vérifiez qu'elle est bien insérée et déverrouillée.")
        battery == BatteryState.STOPPED -> return stopped(
            "En pause : batterie presque vide",
            "Branchez le téléphone, il reprend aussitôt." + waiting(inFlight),
        )
        health.signalStrength <= 0 -> return stopped("En pause : pas de réseau", "Déplacez le téléphone là où il capte." + waiting(inFlight))
    }
    when (connection) {
        is ConnectionState.Disabled -> return PhoneStatus(
            "En pause depuis la console",
            "Réactivez-le dans Appareils : il reprend tout seul.",
            ready = false,
            reachable = false,
        )
        is ConnectionState.Reconnecting -> return PhoneStatus(
            "Hors ligne",
            "Vérifiez la connexion à Internet. Nouvel essai dans ${connection.retryInSeconds} s.",
            ready = true,
            reachable = false,
            fault = true,
        )
        ConnectionState.Connecting, ConnectionState.Idle ->
            return PhoneStatus("Connexion au serveur", "Cela prend quelques secondes.", ready = true, reachable = false)
        else -> Unit
    }

    val hours = policy?.availability
    if (hours != null && !isOpen(hours, now)) {
        return PhoneStatus(
            "En pause : hors des horaires",
            "Il envoie : ${hoursSummary(hours.windowsList).replaceFirstChar(Char::lowercase)}.",
            ready = false,
            reachable = true,
        )
    }
    val day = when (sentToday) {
        0 -> "Rien d'envoyé aujourd'hui."
        1 -> "1\u00a0envoyé aujourd'hui."
        else -> "$sentToday\u00a0envoyés aujourd'hui."
    }
    return PhoneStatus(
        title = "Prêt à envoyer",
        detail = when {
            battery == BatteryState.LOW -> "Batterie faible : il passe après vos autres téléphones. Branchez-le."
            inFlight == 1 -> "1\u00a0message en cours. $day"
            inFlight > 1 -> "$inFlight\u00a0messages en cours. $day"
            else -> "Aucun message en attente. $day"
        },
        ready = true,
        reachable = true,
    )
}

private fun waiting(n: Int): String = when (n) {
    0 -> ""
    1 -> " 1\u00a0message attend."
    else -> " $n\u00a0messages attendent."
}

/** The zone the rules are read in: theirs, else the phone's. */
internal fun zoneOf(name: String): ZoneId = runCatching { ZoneId.of(name) }.getOrDefault(ZoneId.systemDefault())
