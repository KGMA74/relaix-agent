package io.github.kgma74.relaix.ui.home

import android.Manifest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kgma74.relaix.connect.ConnectionState
import io.github.kgma74.relaix.health.BatteryState
import io.github.kgma74.relaix.jobs.JobRecord
import io.github.kgma74.relaix.ui.components.Group
import io.github.kgma74.relaix.ui.components.GroupRow
import io.github.kgma74.relaix.ui.components.Lcd
import io.github.kgma74.relaix.ui.components.LcdMessage
import io.github.kgma74.relaix.ui.components.LcdStatusLine
import io.github.kgma74.relaix.ui.components.Meter
import io.github.kgma74.relaix.ui.components.PagePadding
import io.github.kgma74.relaix.ui.components.PrimaryButton
import io.github.kgma74.relaix.ui.components.Relay
import io.github.kgma74.relaix.ui.components.RowDivider
import io.github.kgma74.relaix.ui.components.rememberPermission
import io.github.kgma74.relaix.ui.messages.MessageRow
import io.github.kgma74.relaix.ui.messages.agoText
import io.github.kgma74.relaix.ui.messages.lastMillis
import io.github.kgma74.relaix.ui.messages.simName
import io.github.kgma74.relaix.ui.status.StatusViewModel
import smsgateway.v1.Device

private const val HOME_MESSAGES = 3

/**
 * One question first: does this phone send? The screen answers it. Under it,
 * only what there is to do, if anything, then the SIMs and the last messages.
 */
@Composable
fun HomeScreen(
    viewModel: StatusViewModel,
    onSeeMessages: () -> Unit,
    onOpenMessage: (JobRecord) -> Unit,
    onLinkAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val health by viewModel.health.collectAsStateWithLifecycle()
    val sims by viewModel.sims.collectAsStateWithLifecycle()
    val jobs by viewModel.recentJobs.collectAsStateWithLifecycle()
    val sentToday by viewModel.sentToday.collectAsStateWithLifecycle()
    val policy by viewModel.policy.collectAsStateWithLifecycle()
    val sms = rememberPermission(Manifest.permission.SEND_SMS)
    val phone = rememberPermission(Manifest.permission.READ_PHONE_STATE)

    HomeContent(
        connection = connection,
        health = health,
        sims = sims,
        jobs = jobs,
        sentToday = sentToday,
        policy = policy,
        smsAllowed = sms.granted,
        phoneAllowed = phone.granted,
        onRemedy = {
            when (it) {
                Remedy.ALLOW_SMS -> sms.request()
                Remedy.ALLOW_PHONE -> phone.request()
                Remedy.LINK_AGAIN -> onLinkAgain()
            }
        },
        onSeeMessages = onSeeMessages,
        onOpenMessage = onOpenMessage,
        modifier = modifier,
    )
}

@Composable
internal fun HomeContent(
    connection: ConnectionState,
    health: Device.DeviceHealth?,
    sims: List<Device.SimInfo>,
    jobs: List<JobRecord>?,
    sentToday: Int,
    policy: Device.DevicePolicy?,
    smsAllowed: Boolean,
    phoneAllowed: Boolean,
    onRemedy: (Remedy) -> Unit,
    onSeeMessages: () -> Unit,
    onOpenMessage: (JobRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val inFlight = jobs.orEmpty().count { !it.status.isTerminal }
    val status = phoneStatus(connection, health, smsAllowed, phoneAllowed, policy, inFlight, sentToday)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = PagePadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp),
    ) {
        item(key = "screen") {
            Lcd {
                LcdStatusLine(
                    carrier = sims.sortedBy { it.slotIndex }.joinToString(", ", transform = ::simName).ifBlank { "Relaix" },
                    signal = health?.signalStrength ?: 0,
                    battery = health?.batteryLevel,
                    charging = health?.isCharging == true,
                    batteryStopped = health != null && BatteryState.of(health.batteryLevel, health.isCharging) == BatteryState.STOPPED,
                )
                LcdMessage(status.title, status.detail, Modifier.padding(top = 30.dp, bottom = 18.dp), bad = status.fault)
                Relay(jobs, reachable = status.reachable, ready = status.ready, fault = status.fault)
            }
        }

        status.remedy?.let { remedy ->
            item(key = "remedy") {
                val (title, detail, action) = when (remedy) {
                    Remedy.ALLOW_SMS -> Triple(
                        "Autoriser l'envoi de SMS",
                        "Android vous demandera de confirmer. Relaix envoie seulement les messages de votre compte.",
                        "Autoriser",
                    )
                    Remedy.ALLOW_PHONE -> Triple(
                        "Autoriser l'état du téléphone",
                        "Pour lire le réseau et les cartes SIM. Relaix n'écoute aucun appel.",
                        "Autoriser",
                    )
                    Remedy.LINK_AGAIN -> Triple(
                        "Relier à nouveau ce téléphone",
                        "Affichez un nouveau QR code dans la console, puis scannez-le ici.",
                        "Relier à nouveau",
                    )
                }
                Group(title = "À faire") {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PrimaryButton(action, onClick = { onRemedy(remedy) }, modifier = Modifier.padding(top = 10.dp))
                    }
                }
            }
        }

        if (sims.isNotEmpty()) {
            item(key = "sims") {
                Group(title = if (sims.size > 1) "Cartes SIM" else "Carte SIM") {
                    sims.sortedBy { it.slotIndex }.forEachIndexed { i, sim ->
                        if (i > 0) RowDivider()
                        SimUsage(sim, sentLastHour(sim, sims, health), policy, alone = sims.size == 1)
                    }
                    // The phone's cap is shared by its SIMs: on one of them it would be a lie.
                    val shared = policy?.limits?.perHour ?: 0
                    if (sims.size > 1 && shared > 0) {
                        RowDivider()
                        UsageRow("Total du téléphone", health?.sentLastHour ?: 0, shared)
                    }
                }
            }
        }

        if (!jobs.isNullOrEmpty()) {
            item(key = "messages") {
                Group(
                    title = "Derniers messages",
                    trailing = {
                        TextButton(onClick = onSeeMessages) { Text("Tout voir", style = MaterialTheme.typography.labelMedium) }
                    },
                ) {
                    jobs.take(HOME_MESSAGES).forEachIndexed { i, job ->
                        if (i > 0) RowDivider()
                        MessageRow(job, sims, time = agoText(job.lastMillis()), onClick = { onOpenMessage(job) })
                    }
                }
            }
        }
    }
}

/** What the SIM sent in the last hour, against its own cap when it has one. */
@Composable
private fun SimUsage(sim: Device.SimInfo, sent: Int, policy: Device.DevicePolicy?, alone: Boolean) {
    val rules = policy?.simsList?.firstOrNull { it.subscriptionId == sim.subscriptionId }
    if (rules?.disabled == true) {
        GroupRow(simName(sim), detail = "Non utilisée, choisi dans Réglages")
        return
    }
    val caps = listOfNotNull(rules?.limits?.perHour, policy?.limits?.perHour?.takeIf { alone })
    UsageRow(simName(sim), sent, caps.filter { it > 0 }.minOrNull())
}

@Composable
private fun UsageRow(name: String, sent: Int, cap: Int?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            if (cap != null) Meter(sent, cap)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(if (cap != null) "$sent sur $cap" else "$sent SMS", style = MaterialTheme.typography.labelMedium)
            Text("en 1 heure", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun sentLastHour(sim: Device.SimInfo, sims: List<Device.SimInfo>, health: Device.DeviceHealth?): Int {
    if (health == null) return 0
    // With one SIM the phone's total is its own, messages sent on "the default SIM" included.
    if (sims.size == 1) return health.sentLastHour
    return health.simsList.firstOrNull { it.subscriptionId == sim.subscriptionId }?.sentLastHour ?: 0
}
