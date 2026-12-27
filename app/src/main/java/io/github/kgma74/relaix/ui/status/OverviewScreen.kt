package io.github.kgma74.relaix.ui.status

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NetworkCell
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kgma74.relaix.config.ServerEndpoint
import io.github.kgma74.relaix.health.BatteryState
import io.github.kgma74.relaix.update.UpdateChecker
import io.github.kgma74.relaix.connect.ConnectionState
import io.github.kgma74.relaix.ui.components.ListCard
import io.github.kgma74.relaix.ui.components.PageHeader
import io.github.kgma74.relaix.ui.components.RelayStrip
import io.github.kgma74.relaix.ui.components.RowDivider
import io.github.kgma74.relaix.ui.components.SectionCard
import io.github.kgma74.relaix.ui.components.SectionLabel
import io.github.kgma74.relaix.ui.components.SignalBars
import io.github.kgma74.relaix.ui.components.StatTile
import io.github.kgma74.relaix.ui.components.StatusChip
import io.github.kgma74.relaix.ui.components.StatusDot
import io.github.kgma74.relaix.ui.theme.PlexMono
import io.github.kgma74.relaix.ui.theme.LocalStatusColors
import io.github.kgma74.relaix.ui.theme.soft
import smsgateway.v1.Device

/**
 * The one-glance answer to "is this phone working".
 *
 * Connection first and largest. Then the checklist the scheduler applies
 * before handing this phone a job — each line either ticked or saying what to
 * do — and only then the raw measurements.
 */
@Composable
fun OverviewScreen(
    modifier: Modifier = Modifier,
    viewModel: StatusViewModel = hiltViewModel(),
) {
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val health by viewModel.health.collectAsStateWithLifecycle()
    val sims by viewModel.sims.collectAsStateWithLifecycle()
    val endpoint by viewModel.endpoint.collectAsStateWithLifecycle()
    val jobs by viewModel.recentJobs.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val status = LocalStatusColors.current

    val update by viewModel.update.collectAsStateWithLifecycle()

    var smsGranted by remember { mutableStateOf(granted(context, Manifest.permission.SEND_SMS)) }
    val smsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { smsGranted = it }

    // Signal, network type and the per-SIM inventory are all behind
    // READ_PHONE_STATE. Without it they read as 0 and blank — not because the
    // phone has no signal, but because it is not allowed to say — and the
    // scheduler sets aside a phone that reports no signal.
    var phoneGranted by remember { mutableStateOf(granted(context, Manifest.permission.READ_PHONE_STATE)) }
    val phoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { phoneGranted = it }

    // USSD codes need CALL_PHONE; forwarding received SMS needs RECEIVE_SMS.
    // Both optional: without them the phone still sends SMS.
    var ussdGranted by remember { mutableStateOf(granted(context, Manifest.permission.CALL_PHONE)) }
    val ussdLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { ussdGranted = it }
    var receiveGranted by remember { mutableStateOf(granted(context, Manifest.permission.RECEIVE_SMS)) }
    val receiveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { receiveGranted = it }

    // The service's notification is a runtime permission since API 33.
    // Denied, the service still runs, silently: nothing on the phone then says
    // that it is connected, which is what the notification is for.
    var notificationsGranted by remember { mutableStateOf(notificationsAllowed(context)) }
    val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { notificationsGranted = it }

    // Doze leaves a foreground service alone, but aggressive OEM battery
    // managers do not: exempting the app is what keeps the stream up for days.
    var batteryExempt by remember { mutableStateOf(ignoresBatteryOptimizations(context)) }

    // Re-read on every health tick: a permission granted (or revoked) from
    // system settings never comes back through the launchers above.
    LaunchedEffect(health) {
        smsGranted = granted(context, Manifest.permission.SEND_SMS)
        phoneGranted = granted(context, Manifest.permission.READ_PHONE_STATE)
        ussdGranted = granted(context, Manifest.permission.CALL_PHONE)
        receiveGranted = granted(context, Manifest.permission.RECEIVE_SMS)
        notificationsGranted = notificationsAllowed(context)
        batteryExempt = ignoresBatteryOptimizations(context)
    }

    val h = health
    val connected = connection is ConnectionState.Connected
    val checks = buildList {
        // What the scheduler checks before handing this phone a job
        // (hub.go: SIM ready, SMS permission, signal, battery), plus the
        // stream it all comes down.
        add(
            Check(
                title = "Connexion au serveur",
                ok = connected,
                detail = if (connected) "Flux ouvert avec la passerelle" else "Les envois arrivent par ce flux",
                problem = "pas de connexion au serveur",
            ),
        )
        add(
            Check(
                title = "Permission SMS",
                ok = smsGranted,
                detail = if (smsGranted) "Accordée" else "Sans elle, le serveur n'envoie aucun job ici",
                problem = "autorisation SMS manquante",
                actionLabel = "Autoriser",
                onAction = { smsLauncher.launch(Manifest.permission.SEND_SMS) },
            ),
        )
        add(
            Check(
                title = "État du téléphone",
                ok = phoneGranted,
                detail = if (phoneGranted) "Signal et SIM lisibles" else "Sans elle, le signal se lit 0 et le serveur écarte ce téléphone",
                problem = "autorisation Téléphone manquante",
                actionLabel = "Autoriser",
                onAction = { phoneLauncher.launch(Manifest.permission.READ_PHONE_STATE) },
            ),
        )
        if (h != null) {
            add(Check("Carte SIM", h.simReady, if (h.simReady) "Prête" else "Aucune SIM utilisable", problem = "aucune SIM utilisable"))
            add(batteryCheck(h))
            // Without the permission, 0 means "unreadable", already a line above.
            if (phoneGranted) {
                add(
                    Check(
                        title = "Signal réseau",
                        ok = h.signalStrength > 0,
                        detail = if (h.signalStrength > 0) {
                            "${h.signalStrength}/4 · ${h.networkType.ifBlank { "réseau inconnu" }}"
                        } else {
                            "Aucun signal : le serveur écarte ce téléphone"
                        },
                        problem = "pas de réseau",
                    ),
                )
            }
        }

        // Optional: shown so they can be fixed from here, never counted
        // against "ready" — the phone sends SMS without any of them.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(
                Check(
                    title = "Notification du service",
                    ok = notificationsGranted,
                    detail = if (notificationsGranted) "L'état de la connexion reste visible" else "Recommandé : sans elle, le service tourne sans rien afficher",
                    required = false,
                    actionLabel = "Autoriser",
                    onAction = { notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                ),
            )
        }
        add(
            Check(
                title = "Optimisation de la batterie",
                ok = batteryExempt,
                detail = if (batteryExempt) "Exemptée : le service n'est pas mis en veille" else "Recommandé : certains fabricants coupent le service sinon",
                required = false,
                actionLabel = "Régler",
                onAction = { openBatteryOptimizationSettings(context) },
            ),
        )
        add(
            Check(
                title = "Codes USSD",
                ok = ussdGranted,
                detail = if (ussdGranted) "Le serveur peut lancer *144# & co." else "Pour exécuter des codes USSD",
                required = false,
                actionLabel = "Autoriser",
                onAction = { ussdLauncher.launch(Manifest.permission.CALL_PHONE) },
            ),
        )
        add(
            Check(
                title = "SMS reçus",
                ok = receiveGranted,
                detail = if (receiveGranted) "Transmis selon les règles" else "Pour transmettre des SMS reçus",
                required = false,
                actionLabel = "Autoriser",
                onAction = { receiveLauncher.launch(Manifest.permission.RECEIVE_SMS) },
            ),
        )
        val u = update
        add(
            Check(
                title = "Application",
                ok = u == null,
                detail = if (u == null) {
                    "Version ${viewModel.appVersion}"
                } else {
                    "Version ${u.version} disponible (vous avez ${viewModel.appVersion})"
                },
                required = false,
                actionLabel = "Télécharger",
                onAction = { openUrl(context, u?.downloadUrl ?: UpdateChecker.RELEASES) },
            ),
        )
    }
    // The first line not met is the reason to give.
    val missing = checks.firstOrNull { it.required && !it.ok }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
    ) {
        item { PageHeader("État", "Ce que la passerelle voit de ce téléphone, à l'instant.") }
        item { ConnectionHero(connection, endpoint, missing) }
        item { RelayStrip(jobs, reachable = connected, ready = missing == null) }
        item { Checklist(checks) }

        if (h != null) {
            item { SectionLabel("Mesures") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        label = if (h.isCharging) "Batterie · en charge" else "Batterie",
                        value = "${h.batteryLevel} %",
                        icon = if (h.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        accent = batteryColour(h, status.ok, status.waiting, status.bad),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "Signal · ${h.networkType.ifBlank { "—" }}",
                        value = if (phoneGranted) "${h.signalStrength}/4" else "—",
                        icon = Icons.Default.NetworkCell,
                        accent = when {
                            !phoneGranted -> MaterialTheme.colorScheme.onSurfaceVariant
                            h.signalStrength <= 0 -> status.bad
                            h.signalStrength == 1 -> status.waiting
                            else -> status.ok
                        },
                        modifier = Modifier.weight(1f),
                        supporting = if (phoneGranted) {
                            { SignalBars(h.signalStrength) }
                        } else {
                            null
                        },
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        label = "Parts envoyées",
                        value = "${h.sentLastHour}",
                        icon = Icons.Default.Sms,
                        hint = "sur la dernière heure",
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = if (sims.size > 1) "Cartes SIM" else "Carte SIM",
                        value = when {
                            sims.isNotEmpty() -> "${sims.size}"
                            h.simReady -> "Prête"
                            else -> "Absente"
                        },
                        icon = Icons.Default.SimCard,
                        accent = if (h.simReady) status.ok else status.bad,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (sims.isNotEmpty()) {
                item { SimList(sims, h.simsList) }
            }
        }
    }
}

private data class Check(
    val title: String,
    val ok: Boolean,
    val detail: String,
    /** False for what the phone sends SMS without: listed, never counted against "ready". */
    val required: Boolean = true,
    /** What to call it when it is the reason the phone is not ready. */
    val problem: String = title,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

@Composable
private fun ConnectionHero(state: ConnectionState, endpoint: ServerEndpoint?, missing: Check?) {
    val status = LocalStatusColors.current
    val (colour, headline, detail) = when (state) {
        ConnectionState.Idle ->
            Triple(MaterialTheme.colorScheme.onSurfaceVariant, "Arrêté", "Pas d'enrôlement actif")
        ConnectionState.Connecting ->
            Triple(status.waiting, "Connexion…", "Ouverture du flux avec la passerelle")
        is ConnectionState.Connected ->
            Triple(status.ok, "Connecté", "Battement toutes les ${state.heartbeatSeconds} s")
        is ConnectionState.Reconnecting ->
            Triple(status.waiting, "Reconnexion", "Nouvel essai dans ${state.retryInSeconds} s · ${state.reason}")
        is ConnectionState.Disabled ->
            Triple(
                status.waiting,
                "Désactivé",
                "Mis en pause depuis le dashboard. Le téléphone revient seul dès sa réactivation (vérifié toutes les ${state.retryInSeconds} s).",
            )
        is ConnectionState.Refused ->
            Triple(status.bad, "Refusé", state.reason)
    }

    SectionCard(color = soft(colour, 0.10f), borderColor = soft(colour, 0.35f)) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(soft(colour, 0.22f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    StatusDot(
                        color = colour,
                        // Only the transient states breathe; a steady light means a
                        // settled state, good or bad.
                        pulsing = state is ConnectionState.Connecting ||
                            state is ConnectionState.Reconnecting,
                        size = 14,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(headline, style = MaterialTheme.typography.headlineSmall, color = colour)
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusChip(
                    text = if (missing == null) "Prêt à envoyer" else "Pas prêt : ${missing.problem}",
                    color = if (missing == null) status.ok else status.waiting,
                )
                if (endpoint != null) {
                    Text(
                        "${endpoint.host}:${endpoint.port}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = PlexMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Checklist(checks: List<Check>) {
    val status = LocalStatusColors.current
    val (required, optional) = checks.partition { it.required }
    val done = required.count { it.ok }
    ListCard(
        title = "Prêt à envoyer",
        trailing = {
            StatusChip(
                "$done / ${required.size}",
                if (done == required.size) status.ok else status.waiting,
            )
        },
    ) {
        Column {
            required.forEachIndexed { index, check ->
                if (index > 0) RowDivider(Modifier.padding(start = 56.dp))
                CheckRow(check)
            }
            if (optional.isNotEmpty()) {
                RowDivider()
                Text(
                    "Facultatif",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                        .semantics { heading() },
                )
                optional.forEachIndexed { index, check ->
                    if (index > 0) RowDivider(Modifier.padding(start = 56.dp))
                    CheckRow(check)
                }
            }
        }
    }
}

/**
 * One line of the checklist: a tick, a cross, or — for an optional line not
 * met — a quiet dash, since red is kept for what stops the phone working.
 */
@Composable
private fun CheckRow(check: Check) {
    val status = LocalStatusColors.current
    val tint = when {
        check.ok -> status.ok
        check.required -> status.bad
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(soft(tint, 0.18f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                when {
                    check.ok -> Icons.Default.Check
                    check.required -> Icons.Default.Close
                    else -> Icons.Default.Remove
                },
                contentDescription = when {
                    check.ok -> "OK"
                    check.required -> "À corriger"
                    else -> "Pas encore fait"
                },
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(check.title, style = MaterialTheme.typography.titleSmall)
            Text(
                check.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!check.ok && check.actionLabel != null && check.onAction != null) {
            FilledTonalButton(shape = MaterialTheme.shapes.small, onClick = check.onAction) { Text(check.actionLabel) }
        }
    }
}

@Composable
private fun SimList(sims: List<Device.SimInfo>, health: List<Device.SimHealth>) {
    val status = LocalStatusColors.current
    ListCard(title = if (sims.size > 1) "Cartes SIM" else "Carte SIM") {
        Column {
            sims.sortedBy { it.slotIndex }.forEachIndexed { index, sim ->
                val h = health.firstOrNull { it.subscriptionId == sim.subscriptionId }
                if (index > 0) RowDivider(Modifier.padding(start = 16.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("SIM ${sim.slotIndex + 1}", style = MaterialTheme.typography.labelMedium)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            sim.carrier.ifBlank { sim.displayName.ifBlank { "Opérateur inconnu" } },
                            style = MaterialTheme.typography.titleSmall,
                        )
                        val sub = listOfNotNull(
                            sim.phoneNumber.takeIf { it.isNotBlank() },
                            "par défaut".takeIf { sim.isDefaultSms },
                            h?.let { "${it.sentLastHour} / h" },
                        ).joinToString(" · ")
                        if (sub.isNotEmpty()) {
                            Text(
                                sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (h != null) {
                        SignalBars(
                            h.signalStrength,
                            color = if (h.simReady && h.signalStrength > 0) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                status.bad
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun granted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

/** Below API 33 the notification needs no permission: allowed unless switched off in settings. */
private fun notificationsAllowed(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        granted(context, Manifest.permission.POST_NOTIFICATIONS)
    } else {
        true
    }

private fun ignoresBatteryOptimizations(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) == true

/**
 * Android's list of apps under battery optimisation, where the user picks
 * Relaix and "Ne pas optimiser". The direct one-tap prompt would need the
 * REQUEST_IGNORE_BATTERY_OPTIMIZATIONS permission; the list needs none.
 */
private fun openBatteryOptimizationSettings(context: Context) {
    val opened = runCatching {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
    if (opened.isFailure) {
        Toast.makeText(context, "Ouvrez Paramètres › Batterie › Relaix", Toast.LENGTH_LONG).show()
    }
}

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

/**
 * Charging changes the meaning of a low battery entirely, which is why the
 * server is told both and the colour follows the pair, not the number.
 */
private fun batteryColour(
    health: Device.DeviceHealth,
    ok: Color,
    waiting: Color,
    bad: Color,
): Color = when (BatteryState.of(health.batteryLevel, health.isCharging)) {
    BatteryState.STOPPED -> bad
    BatteryState.LOW -> waiting
    BatteryState.OK -> ok
}

/** The battery as the gateway judges it: it sends down to the stop level. */
private fun batteryCheck(health: Device.DeviceHealth): Check {
    val state = BatteryState.of(health.batteryLevel, health.isCharging)
    return Check(
        title = "Batterie",
        ok = state != BatteryState.STOPPED,
        detail = when (state) {
            BatteryState.STOPPED ->
                "${health.batteryLevel} % : à ${BatteryState.STOP_AT} % ou moins, il n'envoie plus. Branchez-le, il reprend aussitôt"
            BatteryState.LOW -> "${health.batteryLevel} % : il envoie encore, mais après vos autres téléphones. Branchez-le"
            BatteryState.OK -> if (health.isCharging) "${health.batteryLevel} %, en charge" else "${health.batteryLevel} %"
        },
        problem = "batterie presque vide",
    )
}
