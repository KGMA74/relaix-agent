package io.github.kgma74.relaix.ui.settings

import android.Manifest
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kgma74.relaix.config.ServerEndpoint
import io.github.kgma74.relaix.connect.ConnectionState
import io.github.kgma74.relaix.ui.components.CountBadge
import io.github.kgma74.relaix.ui.components.Group
import io.github.kgma74.relaix.ui.components.GroupRow
import io.github.kgma74.relaix.ui.components.PagePadding
import io.github.kgma74.relaix.ui.components.PageTitle
import io.github.kgma74.relaix.ui.components.RowDivider
import io.github.kgma74.relaix.ui.components.rememberBatteryExemption
import io.github.kgma74.relaix.ui.components.rememberNotificationPermission
import io.github.kgma74.relaix.ui.components.rememberPermission
import io.github.kgma74.relaix.ui.messages.simName
import io.github.kgma74.relaix.ui.pin.PinViewModel
import io.github.kgma74.relaix.ui.status.StatusViewModel
import smsgateway.v1.Device

/** The pages behind the settings. A SIM's rules are the phone's pages, opened for that SIM. */
sealed interface SettingsPage {
    data class Hours(val sim: Int? = null) : SettingsPage
    data class Recipients(val sim: Int? = null) : SettingsPage
    data class Limits(val sim: Int? = null) : SettingsPage
    data class Sim(val sim: Int) : SettingsPage
    data object Codes : SettingsPage
    data object Pins : SettingsPage
    data object Menus : SettingsPage
    data object Permissions : SettingsPage
    data object Server : SettingsPage
    data object About : SettingsPage
}

/** What the settings list says of each page, so most answers need no tap. */
internal data class SettingsSummary(
    val policy: Device.DevicePolicy?,
    val sims: List<Device.SimInfo>,
    val codes: Int,
    val codesPending: Int,
    val simsWithPin: Set<Int>,
    val menus: Boolean,
    val permissionsMissing: Int,
    val endpoint: ServerEndpoint?,
    val connection: ConnectionState,
    val phoneName: String,
    val version: String,
    val newVersion: String?,
)

@Composable
fun SettingsScreen(
    statusViewModel: StatusViewModel,
    pinViewModel: PinViewModel,
    onOpen: (SettingsPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val policy by statusViewModel.policy.collectAsStateWithLifecycle()
    val sims by pinViewModel.sims.collectAsStateWithLifecycle()
    val approvals by pinViewModel.approvals.collectAsStateWithLifecycle()
    val pending by pinViewModel.pending.collectAsStateWithLifecycle()
    val configured by pinViewModel.configured.collectAsStateWithLifecycle()
    val menus by pinViewModel.ussdMenus.collectAsStateWithLifecycle()
    val endpoint by statusViewModel.endpoint.collectAsStateWithLifecycle()
    val connection by statusViewModel.connection.collectAsStateWithLifecycle()
    val update by statusViewModel.update.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        pinViewModel.refreshSims()
        onPauseOrDispose { }
    }
    val permissions = listOf(
        rememberPermission(Manifest.permission.SEND_SMS),
        rememberPermission(Manifest.permission.READ_PHONE_STATE),
        rememberPermission(Manifest.permission.CALL_PHONE),
        rememberPermission(Manifest.permission.RECEIVE_SMS),
        rememberNotificationPermission(),
        rememberBatteryExemption(),
    )

    SettingsContent(
        SettingsSummary(
            policy = policy,
            sims = sims,
            codes = approvals.size,
            codesPending = pending.size,
            simsWithPin = configured,
            menus = menus,
            permissionsMissing = permissions.count { !it.granted },
            endpoint = endpoint,
            connection = connection,
            phoneName = phoneName(),
            version = statusViewModel.appVersion,
            newVersion = update?.version,
        ),
        onOpen = onOpen,
        modifier = modifier,
    )
}

@Composable
internal fun SettingsContent(s: SettingsSummary, onOpen: (SettingsPage) -> Unit, modifier: Modifier = Modifier) {
    // Rules not received yet are not "à toute heure".
    fun rule(read: (Device.DevicePolicy) -> String) = s.policy?.let(read) ?: "Pas encore reçu du serveur"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = PagePadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        item { PageTitle("Réglages") }
        item {
            Group(title = "Envoi des messages") {
                GroupRow("Horaires", detail = rule { hoursSummary(it.availability.windowsList) }, icon = Icons.Outlined.Schedule, onClick = { onOpen(SettingsPage.Hours()) })
                RowDivider()
                GroupRow("Destinataires", detail = rule { recipientsSummary(it.accept) }, icon = Icons.Outlined.Public, onClick = { onOpen(SettingsPage.Recipients()) })
                RowDivider()
                GroupRow("Plafonds", detail = rule { limitsSummary(it.limits) }, icon = Icons.Outlined.Speed, onClick = { onOpen(SettingsPage.Limits()) })
                s.sims.sortedBy { it.slotIndex }.forEach { sim ->
                    RowDivider()
                    GroupRow(
                        simName(sim),
                        detail = rule { p -> simSummary(p.simsList.firstOrNull { it.subscriptionId == sim.subscriptionId }) },
                        icon = Icons.Outlined.SimCard,
                        onClick = { onOpen(SettingsPage.Sim(sim.subscriptionId)) },
                    )
                }
            }
        }
        item {
            Group(title = "Codes USSD et mobile money") {
                GroupRow(
                    "Codes autorisés",
                    detail = when {
                        s.codesPending == 1 -> "1 code attend votre accord"
                        s.codesPending > 1 -> "${s.codesPending} codes attendent votre accord"
                        s.codes == 0 -> "Aucun"
                        s.codes == 1 -> "1 code"
                        else -> "${s.codes} codes"
                    },
                    icon = Icons.Outlined.Tag,
                    onClick = { onOpen(SettingsPage.Codes) },
                    trailing = { if (s.codesPending > 0) CountBadge(s.codesPending) },
                )
                RowDivider()
                val withPin = s.sims.filter { it.subscriptionId in s.simsWithPin }
                GroupRow(
                    "Code PIN des SIM",
                    detail = if (withPin.isEmpty()) "Aucun" else "Enregistré pour ${withPin.joinToString(", ", transform = ::simName)}",
                    icon = Icons.Outlined.Lock,
                    onClick = { onOpen(SettingsPage.Pins) },
                )
                RowDivider()
                GroupRow("Répondre aux menus", detail = if (s.menus) "Activé" else "Désactivé", icon = Icons.Outlined.TouchApp, onClick = { onOpen(SettingsPage.Menus) })
            }
        }
        item {
            Group(title = "Ce téléphone") {
                GroupRow(
                    "Autorisations",
                    detail = when (s.permissionsMissing) {
                        0 -> "Toutes accordées"
                        1 -> "1 à accorder"
                        else -> "${s.permissionsMissing} à accorder"
                    },
                    icon = Icons.Outlined.VerifiedUser,
                    onClick = { onOpen(SettingsPage.Permissions) },
                )
                RowDivider()
                GroupRow(
                    "Serveur",
                    detail = listOfNotNull(s.endpoint?.host, connectionWord(s.connection)).joinToString(", "),
                    icon = Icons.Outlined.Dns,
                    onClick = { onOpen(SettingsPage.Server) },
                )
                RowDivider()
                GroupRow(
                    "À propos",
                    detail = s.newVersion?.let { "Version $it disponible" } ?: "${s.phoneName}, version ${s.version}",
                    icon = Icons.Outlined.PhoneAndroid,
                    onClick = { onOpen(SettingsPage.About) },
                    trailing = { if (s.newVersion != null) CountBadge(1) },
                )
            }
        }
    }
}

/** A SIM's own rules in a line, or that it has none. */
internal fun simSummary(rules: Device.SimPolicy?): String {
    if (rules == null) return "Suit les règles du téléphone"
    if (rules.disabled) return "Non utilisée"
    val own = listOfNotNull(
        "ses horaires".takeIf { rules.availability.windowsCount > 0 },
        "ses destinataires".takeIf { rules.accept.countriesCount > 0 || rules.accept.recipientPattern.isNotBlank() },
        "ses plafonds".takeIf { rules.limits.perHour > 0 || rules.limits.perDay > 0 },
    )
    return if (own.isEmpty()) "Suit les règles du téléphone" else "En plus : ${own.joinToString(", ")}"
}

internal fun connectionWord(c: ConnectionState): String = when (c) {
    is ConnectionState.Connected -> "connecté"
    ConnectionState.Connecting, ConnectionState.Idle -> "connexion"
    is ConnectionState.Reconnecting -> "hors ligne"
    is ConnectionState.Disabled -> "désactivé depuis la console"
    is ConnectionState.Refused -> "refusé"
}

internal fun phoneName(): String {
    val maker = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
    return if (Build.MODEL.startsWith(maker, ignoreCase = true)) Build.MODEL else "$maker ${Build.MODEL}"
}
