package io.github.kgma74.relaix.ui.components

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/** A runtime permission, and the way to ask for it. */
class PermissionHandle(val granted: Boolean, val request: () -> Unit)

/**
 * Read again on every return to the app: a permission changed in Android's
 * settings never comes back through a launcher. Once Android has stopped
 * asking, [PermissionHandle.request] opens those settings instead of doing
 * nothing.
 */
@Composable
fun rememberPermission(permission: String): PermissionHandle {
    val context = LocalContext.current
    var granted by remember(permission) { mutableStateOf(isGranted(context, permission)) }
    LifecycleResumeEffect(permission) {
        granted = isGranted(context, permission)
        onPauseOrDispose { }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        val activity = context.activity()
        if (!ok && activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)) {
            openSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, ownPackage = true)
        }
    }
    return PermissionHandle(granted) { launcher.launch(permission) }
}

/** Below API 33 a notification needs no permission. */
@Composable
fun rememberNotificationPermission(): PermissionHandle =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        rememberPermission(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        PermissionHandle(granted = true) {}
    }

/**
 * Whether Android leaves the service awake. Some makers put it to sleep
 * otherwise. The list of apps is opened, not the one-tap prompt, which would
 * need a permission of its own.
 */
@Composable
fun rememberBatteryExemption(): PermissionHandle {
    val context = LocalContext.current
    var exempt by remember { mutableStateOf(isBatteryExempt(context)) }
    LifecycleResumeEffect(Unit) {
        exempt = isBatteryExempt(context)
        onPauseOrDispose { }
    }
    return PermissionHandle(exempt) { openSettings(context, Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }
}

private fun isGranted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun isBatteryExempt(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

/** Opens one of Android's settings pages, or the settings themselves where that page is missing. */
fun openSettings(context: Context, action: String, ownPackage: Boolean = false) {
    val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (ownPackage) intent.data = Uri.fromParts("package", context.packageName, null)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
