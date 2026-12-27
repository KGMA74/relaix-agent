package io.github.kgma74.relaix.ui.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kgma74.relaix.connect.ConnectionState
import io.github.kgma74.relaix.ui.components.Group
import io.github.kgma74.relaix.ui.components.GroupRow
import io.github.kgma74.relaix.ui.components.Note
import io.github.kgma74.relaix.ui.components.PermissionHandle
import io.github.kgma74.relaix.ui.components.PrimaryButton
import io.github.kgma74.relaix.ui.components.RowDivider
import io.github.kgma74.relaix.ui.components.SecondaryButton
import io.github.kgma74.relaix.ui.components.SubPage
import io.github.kgma74.relaix.ui.components.rememberBatteryExemption
import io.github.kgma74.relaix.ui.components.rememberNotificationPermission
import io.github.kgma74.relaix.ui.components.rememberPermission
import io.github.kgma74.relaix.ui.status.StatusViewModel
import io.github.kgma74.relaix.ui.theme.LocalStatusColors
import io.github.kgma74.relaix.update.UpdateChecker

/** What Android lets Relaix do, and why each is asked for. */
@Composable
fun PermissionsPage(onBack: () -> Unit) {
    val needed = listOf(
        Ask("Envoyer des SMS", "Sans elle, aucun message ne part.", rememberPermission(Manifest.permission.SEND_SMS)),
        Ask("État du téléphone", "Pour lire le réseau et les cartes SIM.", rememberPermission(Manifest.permission.READ_PHONE_STATE)),
    )
    val optional = listOf(
        Ask("Lancer des codes USSD", "Pour les codes comme *144#.", rememberPermission(Manifest.permission.CALL_PHONE)),
        Ask("Recevoir les SMS", "Pour transmettre ceux que vos règles choisissent.", rememberPermission(Manifest.permission.RECEIVE_SMS)),
        Ask("Notification", "Montre si le téléphone est en ligne, sans ouvrir l'application.", rememberNotificationPermission()),
        Ask("Rester actif en veille", "Certains téléphones coupent Relaix sinon.", rememberBatteryExemption()),
    )
    PermissionsContent(needed, optional, onBack)
}

internal class Ask(val title: String, val why: String, val handle: PermissionHandle)

@Composable
internal fun PermissionsContent(needed: List<Ask>, optional: List<Ask>, onBack: () -> Unit) {
    SubPage("Autorisations", onBack) {
        AskGroup("Indispensables", needed)
        AskGroup("Selon votre usage", optional)
        Note("Tout se retire à tout moment dans les réglages d'Android.")
    }
}

@Composable
private fun AskGroup(title: String, asks: List<Ask>) {
    Group(title = title) {
        asks.forEachIndexed { i, ask ->
            if (i > 0) RowDivider()
            GroupRow(
                ask.title,
                detail = ask.why,
                trailing = {
                    if (ask.handle.granted) {
                        Icon(Icons.Outlined.Check, "Accordée", tint = LocalStatusColors.current.ok, modifier = Modifier.size(22.dp))
                    } else {
                        TextButton(onClick = ask.handle.request) { Text("Autoriser") }
                    }
                },
            )
        }
    }
}

/** The server this phone works for, and the way out. */
@Composable
fun ServerPage(viewModel: StatusViewModel, onBack: () -> Unit) {
    val endpoint by viewModel.endpoint.collectAsStateWithLifecycle()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val deviceId by viewModel.deviceId.collectAsStateWithLifecycle()
    val connected = connection is ConnectionState.Connected
    val status = LocalStatusColors.current
    var confirming by remember { mutableStateOf(false) }
    // Leaving waits for the server to close the stream, a few seconds at most.
    var leaving by remember { mutableStateOf(false) }

    SubPage(
        "Serveur",
        onBack,
        footer = {
            if (leaving) {
                PrimaryButton("Départ en cours", onClick = {}, busy = true)
            } else {
                SecondaryButton("Retirer ce téléphone", onClick = { confirming = true }, color = status.bad)
            }
        },
    ) {
        Group {
            GroupRow("Adresse", detail = endpoint?.let { "${it.host}, port ${it.port}" } ?: "Inconnue")
            RowDivider()
            GroupRow(
                "Connexion",
                detail = when (val c = connection) {
                    is ConnectionState.Reconnecting -> "Hors ligne : ${c.reason}"
                    is ConnectionState.Refused -> "Refusée : ${c.reason}"
                    else -> connectionWord(c).replaceFirstChar(Char::uppercase)
                },
            )
            RowDivider()
            GroupRow("Chiffrement", detail = if (endpoint?.useTls == true) "Oui" else "Non, réseau local seulement")
            deviceId?.let { id ->
                RowDivider()
                GroupRow("Identifiant pour l'API", detail = id, trailing = { CopyButton(id, "Identifiant copié") })
            }
        }
        Note("Retirer ce téléphone arrête les envois et efface son accès. Pour revenir, il faudra un nouveau QR code.")
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Retirer ce téléphone ?") },
            text = {
                Text(
                    if (connected) {
                        "Il n'enverra plus de messages et disparaîtra de la console."
                    } else {
                        "Il est hors ligne : il restera dans la console, où vous pourrez le supprimer."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    leaving = true
                    viewModel.forget()
                }) { Text("Retirer", color = status.bad) }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Annuler") } },
        )
    }
}

@Composable
fun AboutPage(viewModel: StatusViewModel, onBack: () -> Unit) {
    val update by viewModel.update.collectAsStateWithLifecycle()
    val context = LocalContext.current
    SubPage(
        "À propos",
        onBack,
        footer = {
            update?.let { u ->
                PrimaryButton("Télécharger la version ${u.version}", onClick = { openUrl(context, u.downloadUrl) })
            }
        },
    ) {
        Group {
            GroupRow("Téléphone", detail = phoneName())
            RowDivider()
            GroupRow("Android", detail = Build.VERSION.RELEASE ?: "Inconnu")
            RowDivider()
            GroupRow("Version de Relaix", detail = viewModel.appVersion.ifBlank { "Inconnue" })
        }
        SecondaryButton("Voir la dernière version publiée", onClick = { openUrl(context, UpdateChecker.RELEASES) })
    }
}

@Composable
private fun CopyButton(text: String, done: String) {
    val context = LocalContext.current
    IconButton(onClick = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("relaix", text))
        // Android 13 and later show their own confirmation.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(context, done, Toast.LENGTH_SHORT).show()
    }) { Icon(Icons.Outlined.ContentCopy, "Copier", Modifier.size(20.dp)) }
}

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}
