package io.github.kgma74.relaix.ui.pin

import android.Manifest
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kgma74.relaix.ui.components.FormSheet
import io.github.kgma74.relaix.ui.components.Group
import io.github.kgma74.relaix.ui.components.GroupRow
import io.github.kgma74.relaix.ui.components.Note
import io.github.kgma74.relaix.ui.components.PrimaryButton
import io.github.kgma74.relaix.ui.components.RowDivider
import io.github.kgma74.relaix.ui.components.SecondaryButton
import io.github.kgma74.relaix.ui.components.SubPage
import io.github.kgma74.relaix.ui.components.openSettings
import io.github.kgma74.relaix.ui.components.rememberPermission
import io.github.kgma74.relaix.ui.messages.simName
import io.github.kgma74.relaix.ui.theme.LocalStatusColors
import io.github.kgma74.relaix.ui.theme.PlexMono

/** The mobile money PIN of each SIM, kept encrypted on this phone and nowhere else. */
@Composable
fun PinsPage(viewModel: PinViewModel, onBack: () -> Unit) {
    val sims by viewModel.sims.collectAsStateWithLifecycle()
    val configured by viewModel.configured.collectAsStateWithLifecycle()
    val phone = rememberPermission(Manifest.permission.READ_PHONE_STATE)
    val vault = rememberVault()
    var editing by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(phone.granted) { viewModel.refreshSims() }

    SubPage("Code PIN des SIM", onBack) {
        if (!vault.secure) LockNeeded()
        when {
            sims.isNotEmpty() -> Group {
                sims.sortedBy { it.slotIndex }.forEachIndexed { i, sim ->
                    if (i > 0) RowDivider()
                    val saved = sim.subscriptionId in configured
                    GroupRow(
                        simName(sim),
                        detail = if (saved) "PIN enregistré" else "Aucun PIN",
                        onClick = if (vault.secure) ({ vault.unlockThen { editing = sim.subscriptionId } }) else null,
                    )
                }
            }
            !phone.granted -> {
                Note("Relaix ne voit pas encore vos cartes SIM.")
                PrimaryButton("Autoriser l'état du téléphone", onClick = phone.request)
            }
            else -> Note("Aucune carte SIM dans ce téléphone.")
        }
        Note("C'est le code secret de votre compte mobile money. Il reste chiffré sur ce téléphone et ne sert qu'aux codes que vous avez autorisés.")
    }

    editing?.let { id ->
        val saved = id in configured
        PinSheet(
            title = sims.firstOrNull { it.subscriptionId == id }?.let(::simName) ?: simScope(id, sims),
            saved = saved,
            onDismiss = { editing = null },
            onSave = {
                viewModel.setPin(id, it)
                editing = null
            },
            onClear = {
                viewModel.clearPin(id)
                editing = null
            },
        )
    }
}

@Composable
private fun PinSheet(title: String, saved: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit, onClear: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    FormSheet(
        title = title,
        subtitle = if (saved) "Le nouveau PIN remplace l'ancien." else null,
        onDismiss = onDismiss,
        action = "Enregistrer",
        actionEnabled = pin.length in 4..8,
        onAction = { onSave(pin) },
    ) {
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter(Char::isDigit).take(8) },
            label = { Text("PIN mobile money") },
            supportingText = { Text("4 à 8 chiffres") },
            visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { shown = !shown }) {
                    Icon(
                        if (shown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (shown) "Masquer le PIN" else "Afficher le PIN",
                    )
                }
            },
            textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = PlexMono, letterSpacing = 6.sp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus),
        )
        if (saved) SecondaryButton("Effacer le PIN enregistré", onClick = onClear, color = LocalStatusColors.current.bad)
    }
}

/** Typing the answers of a USSD menu, which only an accessibility service can do. */
@Composable
fun MenusPage(viewModel: PinViewModel, onBack: () -> Unit) {
    val on by viewModel.ussdMenus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    SubPage(
        "Répondre aux menus",
        onBack,
        footer = {
            val open = { openSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS) }
            if (on) SecondaryButton("Ouvrir les réglages d'Android", onClick = open) else PrimaryButton("Activer dans les réglages d'Android", onClick = open)
        },
    ) {
        Group {
            GroupRow(
                "Répondre à la place de quelqu'un",
                trailing = {
                    Text(
                        if (on) "Activé" else "Désactivé",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (on) LocalStatusColors.current.ok else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
        Note("Certains codes ouvrent un menu et attendent des réponses, souvent le PIN à la fin. Relaix peut lire ce menu et taper les réponses. Sans cela, ces codes sont refusés.")
        Note("Il n'agit que pendant un code lancé depuis votre compte. Le reste de l'écran n'est ni lu, ni touché.")
        if (!on) Note("Dans la liste d'Android, choisissez Relaix, puis activez-le. Android affichera un avertissement général, c'est normal.")
    }
}
