package io.github.kgma74.relaix.ui.pin

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.kgma74.relaix.ui.components.Group
import io.github.kgma74.relaix.ui.components.PrimaryButton
import io.github.kgma74.relaix.ui.components.openSettings
import io.github.kgma74.relaix.ui.messages.simName
import smsgateway.v1.Device

/** The screen lock, asked before anything about the PINs changes. */
class Vault(
    /** The phone has a screen lock at all. Without one, nothing here can change. */
    val secure: Boolean,
    /** Runs the action once the person has unlocked. */
    val unlockThen: (() -> Unit) -> Unit,
)

@Composable
fun rememberVault(): Vault {
    val context = LocalContext.current
    val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    // Read again on every return: the lock is set in Android's settings.
    var secure by remember { mutableStateOf(keyguard.isDeviceSecure) }
    LifecycleResumeEffect(Unit) {
        secure = keyguard.isDeviceSecure
        onPauseOrDispose { }
    }
    var afterUnlock by remember { mutableStateOf<(() -> Unit)?>(null) }
    val unlock = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) afterUnlock?.invoke()
        afterUnlock = null
    }
    return Vault(secure) { action ->
        @Suppress("DEPRECATION") // the replacement, BiometricPrompt, needs a FragmentActivity
        val intent = keyguard.createConfirmDeviceCredentialIntent("Relaix", "Confirmez que c'est bien vous")
        if (intent != null) {
            afterUnlock = action
            unlock.launch(intent)
        }
    }
}

/** Shown in place of nothing working, when the phone has no screen lock. */
@Composable
internal fun LockNeeded() {
    val context = LocalContext.current
    Group(title = "À faire") {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Protéger ce téléphone", style = MaterialTheme.typography.titleMedium)
            Text(
                "Choisissez un code, un schéma ou une empreinte. Relaix le demande avant de toucher à vos codes PIN.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PrimaryButton("Ouvrir les réglages", onClick = { openSettings(context, Settings.ACTION_SECURITY_SETTINGS) }, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

/**
 * Which SIM an approval covers. Approvals are kept by subscription id, which
 * Android numbers on its own, so the id is never shown as a slot.
 */
internal fun simScope(subscriptionId: Int, sims: List<Device.SimInfo>): String {
    if (subscriptionId == 0) return "Toutes les SIM"
    return sims.firstOrNull { it.subscriptionId == subscriptionId }?.let(::simName) ?: "SIM absente"
}
