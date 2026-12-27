package io.github.kgma74.relaix.ui.enroll

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kgma74.relaix.ui.components.BrandMark
import io.github.kgma74.relaix.ui.components.ButtonHeight
import io.github.kgma74.relaix.ui.components.FormSheet
import io.github.kgma74.relaix.ui.components.Lcd
import io.github.kgma74.relaix.ui.components.LcdMessage
import io.github.kgma74.relaix.ui.components.Note
import io.github.kgma74.relaix.ui.components.PagePadding
import io.github.kgma74.relaix.ui.components.PrimaryButton
import io.github.kgma74.relaix.ui.components.Relay
import io.github.kgma74.relaix.ui.components.SecondaryButton
import io.github.kgma74.relaix.ui.theme.LocalStatusColors
import io.github.kgma74.relaix.ui.theme.PlexMono

/**
 * First screen a handset ever shows: joining the fleet.
 *
 * Scanning is the offered path and manual entry the fallback below it. The
 * fallback exists on purpose — it made the whole enrollment path testable
 * against a real server before the camera worked, and it still rescues a
 * screen too dim or a code that will not focus.
 */
@Composable
fun EnrollmentScreen(
    modifier: Modifier = Modifier,
    viewModel: EnrollmentViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pasting by remember { mutableStateOf(false) }

    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    // Set once the camera has been refused here. After a second refusal
    // Android stops showing its prompt and answers no at once, so without a
    // word on screen the scan button would just seem dead.
    var cameraRefused by remember { mutableStateOf(false) }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        cameraGranted = granted
        cameraRefused = !granted
        // A refusal is not a dead end: manual entry stays below.
        if (granted) viewModel.startScanning()
    }

    if (state.isScanning) {
        ScanningView(
            onScanned = viewModel::onScanned,
            onCancel = viewModel::stopScanning,
            modifier = modifier,
        )
        return
    }

    EnrollmentContent(
        enrolling = state.isEnrolling,
        error = state.error,
        cameraRefused = cameraRefused && !cameraGranted,
        onScan = { if (cameraGranted) viewModel.startScanning() else cameraLauncher.launch(Manifest.permission.CAMERA) },
        onPaste = { pasting = true },
        modifier = modifier,
    )

    // What was pasted lives in the view model: a failed enrollment reopens
    // on the same text, only the error to read on the screen behind.
    if (pasting) {
        FormSheet(
            title = "Coller la configuration",
            subtitle = "Dans la console, appuyez sur « Copier la configuration » sous le QR code.",
            onDismiss = { pasting = false },
            action = "Relier",
            actionEnabled = state.canSubmit,
            onAction = {
                pasting = false
                viewModel.enroll()
            },
        ) {
            OutlinedTextField(
                value = state.payloadText,
                onValueChange = viewModel::onPayloadChange,
                label = { Text("Configuration") },
                placeholder = { Text("""{"endpoint":"grpc://…","token":"…"}""", fontFamily = PlexMono) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = PlexMono),
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.label,
                onValueChange = viewModel::onLabelChange,
                label = { Text("Nom, facultatif") },
                placeholder = { Text("Téléphone du bureau") },
                supportingText = { Text("Le nom de ce téléphone dans la console.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** What the phone is about to become, how, and the one button that does it. */
@Composable
internal fun EnrollmentContent(
    enrolling: Boolean,
    error: EnrollmentError?,
    cameraRefused: Boolean,
    onScan: () -> Unit,
    onPaste: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = LocalStatusColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            // Edge to edge with no Scaffold around it: the insets are its own.
            .safeDrawingPadding()
            .wrapContentWidth()
            .widthIn(max = 480.dp)
            .padding(PagePadding),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                Modifier.padding(start = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BrandMark(size = 30.dp)
                Text("Relaix", style = MaterialTheme.typography.titleLarge)
            }
            Lcd {
                LcdMessage(
                    "Reliez ce téléphone",
                    "Il enverra les SMS de votre compte Relaix avec sa propre carte SIM.",
                    Modifier.padding(top = 10.dp, bottom = 18.dp),
                )
                Relay(jobs = null, reachable = false, ready = true, fault = false)
            }
            Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Sur votre ordinateur", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Ouvrez la console Relaix, puis Appareils et « Ajouter un téléphone ». Un QR code s'affiche.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (cameraRefused) Note("L'appareil photo est refusé. Autorisez-le dans les réglages d'Android, ou collez la configuration.")
            error?.let {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(it.message, color = status.bad, style = MaterialTheme.typography.titleMedium)
                    // The raw cause, for whoever reads the server's log beside it.
                    it.detail?.let { detail ->
                        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // One at a time: a second scan would spend a new token while the first is still out.
            PrimaryButton(if (enrolling) "Liaison en cours" else "Scanner le QR code", onClick = onScan, busy = enrolling)
            TextButton(onClick = onPaste, enabled = !enrolling, modifier = Modifier.fillMaxWidth().height(ButtonHeight)) {
                Text("Coller la configuration", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ScanningView(
    onScanned: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Back leaves the camera for the enrollment screen, not the app.
    BackHandler(onBack = onCancel)

    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(PagePadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "Visez le QR code",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "Le téléphone se relie dès que le code est lu.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Square and within what is left of the screen: a fixed height put
        // the Cancel button off screen in landscape and on small phones.
        QrScanner(
            onScanned = onScanned,
            modifier = Modifier
                .weight(1f, fill = false)
                .aspectRatio(1f)
                .clip(MaterialTheme.shapes.large)
                .semantics { contentDescription = "Aperçu de la caméra" },
        )
        SecondaryButton("Annuler", onClick = onCancel)
    }
}
