package io.github.kgma74.relaix.ui.pin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kgma74.relaix.automation.AutomationRules
import io.github.kgma74.relaix.pin.PendingTemplate
import io.github.kgma74.relaix.pin.PinApproval
import io.github.kgma74.relaix.ui.components.FormSheet
import io.github.kgma74.relaix.ui.components.Group
import io.github.kgma74.relaix.ui.components.GroupRow
import io.github.kgma74.relaix.ui.components.Lcd
import io.github.kgma74.relaix.ui.components.Note
import io.github.kgma74.relaix.ui.components.NumberRow
import io.github.kgma74.relaix.ui.components.PrimaryButton
import io.github.kgma74.relaix.ui.components.RowDivider
import io.github.kgma74.relaix.ui.components.SecondaryButton
import io.github.kgma74.relaix.ui.components.SubPage
import io.github.kgma74.relaix.ui.theme.LocalLcdColors
import io.github.kgma74.relaix.ui.theme.LocalStatusColors
import io.github.kgma74.relaix.ui.theme.PlexMono
import smsgateway.v1.Device

/** A code being looked at: asked for by an automation, or typed here. */
internal data class CodeRequest(val sim: Int, val template: String, val askedBy: String?)

/**
 * The codes that may use a SIM's PIN. The ones waiting come first: until they
 * are allowed, the automation that needs them does nothing.
 */
@Composable
fun CodesPage(viewModel: PinViewModel, onBack: () -> Unit) {
    val sims by viewModel.sims.collectAsStateWithLifecycle()
    val approvals by viewModel.approvals.collectAsStateWithLifecycle()
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    val vault = rememberVault()
    var request by remember { mutableStateOf<CodeRequest?>(null) }
    var opened by remember { mutableStateOf<PinApproval?>(null) }

    val current = request
    if (current != null) {
        AllowCodePage(
            request = current,
            sims = sims,
            onLater = { request = null },
            onAllow = { approval ->
                vault.unlockThen {
                    viewModel.approve(approval)
                    request = null
                }
            },
        )
        return
    }

    CodesContent(
        pending = pending,
        approvals = approvals,
        sims = sims,
        secure = vault.secure,
        onReview = { request = CodeRequest(it.subscriptionId, it.template, it.automation) },
        onOpen = { opened = it },
        onAdd = { request = CodeRequest(0, "", null) },
        onBack = onBack,
    )

    opened?.let { a ->
        FormSheet(title = "Code autorisé", onDismiss = { opened = null }) {
            Text(a.template, style = MaterialTheme.typography.titleMedium, fontFamily = PlexMono)
            Group {
                GroupRow("Carte SIM", detail = simScope(a.subscriptionId, sims))
                RowDivider()
                GroupRow("Limites", detail = capsText(a))
            }
            SecondaryButton(
                "Ne plus autoriser",
                enabled = vault.secure,
                color = LocalStatusColors.current.bad,
                onClick = {
                    opened = null
                    vault.unlockThen { viewModel.revoke(a) }
                },
            )
        }
    }
}

@Composable
internal fun CodesContent(
    pending: List<PendingTemplate>,
    approvals: List<PinApproval>,
    sims: List<Device.SimInfo>,
    secure: Boolean,
    onReview: (PendingTemplate) -> Unit,
    onOpen: (PinApproval) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
) {
    SubPage(
        "Codes autorisés",
        onBack,
        footer = { SecondaryButton("Ajouter un code", onClick = onAdd, enabled = secure) },
    ) {
        if (!secure) LockNeeded()
        if (pending.isNotEmpty()) {
            Group(title = if (pending.size == 1) "Attend votre accord" else "Attendent votre accord") {
                pending.forEachIndexed { i, p ->
                    if (i > 0) RowDivider()
                    GroupRow(p.automation, detail = readable(p.template), onClick = if (secure) ({ onReview(p) }) else null)
                }
            }
        }
        if (approvals.isNotEmpty()) {
            Group(title = "Autorisés") {
                approvals.forEachIndexed { i, a ->
                    if (i > 0) RowDivider()
                    GroupRow(readable(a.template), detail = "${simScope(a.subscriptionId, sims)}, ${capsText(a)}", onClick = { onOpen(a) })
                }
            }
        }
        Note(
            if (approvals.isEmpty() && pending.isEmpty()) {
                "Aucun code pour l'instant. Un code qui a besoin de votre PIN est refusé tant que vous ne l'avez pas autorisé ici."
            } else {
                "Un code qui a besoin de votre PIN est refusé tant qu'il n'est pas dans cette liste."
            },
        )
    }
}

/** A variable in a template: {to}, {amount}, {pin}, or a calculation such as {amount * 2}. */
private val VARIABLE = Regex("""\{([A-Za-z][A-Za-z0-9]*|[A-Za-z0-9. ()+*/-]+)\}""")
private val SHAPE = Regex("""^[*#]([0-9*#+]|${VARIABLE.pattern})*#$""")

/** The template with its variables in words: "*144*2*1*numéro*montant*••••#". */
internal fun readable(template: String): String = VARIABLE.replace(template) {
    when (val name = it.groupValues[1]) {
        "pin" -> "••••"
        "to" -> "numéro"
        "from" -> "expéditeur"
        "amount" -> "montant"
        else -> name
    }
}

internal fun capsText(a: PinApproval): String = listOfNotNull(
    if (a.maxPerDay == 1) "1 fois par jour" else "${a.maxPerDay} fois par jour",
    a.maxAmount?.let { "${grouped(it)} au plus chaque fois" },
    a.maxTotalPerDay?.let { "${grouped(it)} au plus par jour" },
).joinToString(", ")

private fun grouped(v: Double): String = "%,d".format(java.util.Locale.FRENCH, v.toLong()).replace('\u202F', ' ')

/**
 * One code, on the screen, with what it may spend. An automation's code is
 * allowed as it is or not at all: only the limits are the owner's to set.
 */
@Composable
internal fun AllowCodePage(
    request: CodeRequest,
    sims: List<Device.SimInfo>,
    onLater: () -> Unit,
    onAllow: (PinApproval) -> Unit,
) {
    val fixed = request.template.isNotEmpty()
    var template by remember { mutableStateOf(request.template) }
    var sim by remember { mutableIntStateOf(request.sim) }
    var maxAmount by remember { mutableStateOf("") }
    var perDay by remember { mutableStateOf("5") }
    var totalPerDay by remember { mutableStateOf("") }

    val shaped = SHAPE.matches(template)
    val templateOk = shaped && "{pin}" in template
    // {amount * 2} reads amount: its caps apply, to the amount dialled.
    val hasAmount = VARIABLE.findAll(template).any { "amount" in AutomationRules.fieldsOf(it.groupValues[1]) }

    SubPage(
        title = if (fixed) "Autoriser ce code ?" else "Ajouter un code",
        onBack = onLater,
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Plus tard", onClick = onLater, modifier = Modifier.weight(1f))
                PrimaryButton(
                    "Autoriser",
                    enabled = templateOk && (perDay.toIntOrNull() ?: 0) > 0,
                    onClick = {
                        onAllow(
                            PinApproval(
                                subscriptionId = sim,
                                template = template,
                                // Without {amount} there is no amount to cap: none is kept.
                                maxAmount = if (hasAmount) maxAmount.toDoubleOrNull() else null,
                                maxPerDay = perDay.toInt(),
                                maxTotalPerDay = if (hasAmount) totalPerDay.toDoubleOrNull() else null,
                                approvedAtMillis = System.currentTimeMillis(),
                            ),
                        )
                    },
                    modifier = Modifier.weight(1.5f),
                )
            }
        },
    ) {
        if (fixed) CodeOnScreen(request, sims) else CodeField(template, shaped, templateOk) { template = it }
        Note("Ce code peut déplacer de l'argent. Votre PIN est ajouté ici, sur ce téléphone. Le serveur ne le voit jamais.")

        if (!fixed && sims.size > 1) {
            Group(title = "Carte SIM") {
                (listOf(0) + sims.map { it.subscriptionId }).forEachIndexed { i, id ->
                    if (i > 0) RowDivider()
                    GroupRow(simScope(id, sims), trailing = { RadioButton(selected = sim == id, onClick = { sim = id }) })
                }
            }
        }

        Group(title = "Limites") {
            if (hasAmount) {
                NumberRow("Montant par opération", maxAmount, onChange = { maxAmount = it }, maxDigits = 9)
                RowDivider()
                NumberRow("Montant par jour", totalPerDay, onChange = { totalPerDay = it }, maxDigits = 9)
                RowDivider()
            }
            NumberRow("Opérations par jour", perDay, onChange = { perDay = it }, placeholder = "Obligatoire", maxDigits = 4)
        }
        if (hasAmount && maxAmount.isEmpty() && totalPerDay.isEmpty()) {
            Note("Sans limite de montant, ce code peut vider le compte. Fixez-en une.", color = LocalStatusColors.current.waiting)
        }
    }
}

@Composable
private fun CodeOnScreen(request: CodeRequest, sims: List<Device.SimInfo>) {
    val lcd = LocalLcdColors.current
    Lcd {
        Text(simScope(request.sim, sims), style = MaterialTheme.typography.labelMedium, color = lcd.muted)
        Text(
            readable(request.template),
            style = MaterialTheme.typography.titleLarge,
            fontFamily = PlexMono,
            color = lcd.ink,
            modifier = Modifier.padding(top = 14.dp),
        )
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            request.askedBy?.let { Text("Demandé par « $it »", style = MaterialTheme.typography.bodyLarge, color = lcd.muted) }
            // What is allowed is this exact string, so it is shown as it is.
            Text(request.template, style = MaterialTheme.typography.bodySmall, fontFamily = PlexMono, color = lcd.muted)
        }
    }
}

@Composable
private fun ColumnScope.CodeField(template: String, shaped: Boolean, ok: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = template,
        onValueChange = { onChange(it.trim()) },
        label = { Text("Code") },
        placeholder = { Text("*144*2*1*{to}*{amount}*{pin}#", fontFamily = PlexMono) },
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = PlexMono),
        isError = template.isNotEmpty() && !ok,
        supportingText = {
            Text(
                when {
                    template.isEmpty() -> "Écrivez {pin} à la place de votre PIN, {to} pour le numéro et {amount} pour le montant."
                    !shaped -> "Le code commence par * ou #, finit par #, et ne contient que des chiffres et des {variables}."
                    !ok -> "Il manque {pin} : sans lui, il n'y a rien à autoriser."
                    else -> "Se lit : ${readable(template)}"
                },
            )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    )
}
