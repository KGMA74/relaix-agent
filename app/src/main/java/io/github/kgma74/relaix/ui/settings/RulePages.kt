package io.github.kgma74.relaix.ui.settings

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kgma74.relaix.connect.ConnectionState
import io.github.kgma74.relaix.policy.CALLING_CODES
import io.github.kgma74.relaix.ui.components.FormSheet
import io.github.kgma74.relaix.ui.components.Group
import io.github.kgma74.relaix.ui.components.GroupRow
import io.github.kgma74.relaix.ui.components.Note
import io.github.kgma74.relaix.ui.components.NumberRow
import io.github.kgma74.relaix.ui.components.PrimaryButton
import io.github.kgma74.relaix.ui.components.RowDivider
import io.github.kgma74.relaix.ui.components.SecondaryButton
import io.github.kgma74.relaix.ui.components.SubPage
import io.github.kgma74.relaix.ui.messages.simName
import io.github.kgma74.relaix.ui.rules.AcceptDraft
import io.github.kgma74.relaix.ui.rules.LimitsDraft
import io.github.kgma74.relaix.ui.rules.PolicyDraft
import io.github.kgma74.relaix.ui.rules.RulesViewModel
import io.github.kgma74.relaix.ui.rules.SaveState
import io.github.kgma74.relaix.ui.rules.SimDraft
import io.github.kgma74.relaix.ui.rules.WindowDraft
import io.github.kgma74.relaix.ui.rules.accepts
import io.github.kgma74.relaix.ui.rules.patternError
import io.github.kgma74.relaix.ui.theme.LocalStatusColors
import io.github.kgma74.relaix.ui.theme.PlexMono
import java.util.Locale

/** What the save button is waiting for, or how the last save went. */
internal data class SaveUi(
    val canSave: Boolean,
    val saving: Boolean = false,
    val note: String? = null,
    val failed: Boolean = false,
)

/**
 * A page that edits the rules and saves them. The server holds the rules: a
 * save is done once it has sent them back, and the page then closes. Leaving
 * with changes asks first.
 */
@Composable
private fun RulePage(
    title: String,
    onBack: () -> Unit,
    viewModel: RulesViewModel,
    valid: Boolean = true,
    content: @Composable ColumnScope.(PolicyDraft) -> Unit,
) {
    val stored by viewModel.stored.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val save by viewModel.save.collectAsStateWithLifecycle()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val dirty by viewModel.dirty.collectAsStateWithLifecycle()
    val connected = connection is ConnectionState.Connected
    var leaving by remember { mutableStateOf(false) }

    LaunchedEffect(save) { if (save is SaveState.Saved) onBack() }

    RulePageContent(
        title = title,
        onBack = { if (dirty) leaving = true else onBack() },
        save = SaveUi(
            // Rules are replaced whole, automations included: before the
            // server's copy has arrived there is nothing safe to send.
            canSave = stored != null && connected && dirty && valid,
            saving = save is SaveState.Saving,
            note = when (val s = save) {
                is SaveState.Failed -> s.message
                else -> when {
                    stored == null -> "Les réglages arrivent du serveur. Patientez avant de les changer."
                    !connected -> "Hors ligne : reconnectez le téléphone pour enregistrer."
                    else -> null
                }
            },
            failed = save is SaveState.Failed,
        ),
        onSave = viewModel::submit,
    ) { content(draft) }

    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            title = { Text("Quitter sans enregistrer ?") },
            text = { Text("Vos changements sur cette page seront perdus.") },
            confirmButton = {
                TextButton(onClick = { leaving = false; onBack() }) { Text("Quitter", color = LocalStatusColors.current.bad) }
            },
            dismissButton = { TextButton(onClick = { leaving = false }) { Text("Continuer") } },
        )
    }
}

@Composable
internal fun RulePageContent(
    title: String,
    onBack: () -> Unit,
    save: SaveUi,
    onSave: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    SubPage(
        title = title,
        onBack = onBack,
        footer = {
            save.note?.let {
                val status = LocalStatusColors.current
                Note(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = if (save.failed) status.bad else status.waiting)
            }
            PrimaryButton("Enregistrer", onClick = onSave, enabled = save.canSave, busy = save.saving)
        },
        content = content,
    )
}

private fun titled(title: String, sim: Int?, viewModel: RulesViewModel): String {
    val info = viewModel.sims.firstOrNull { it.subscriptionId == sim } ?: return title
    return "$title, ${simName(info)}"
}

// ---------------------------------------------------------------------------
// Hours
// ---------------------------------------------------------------------------

/** When messages may leave, for the phone or, on top of it, for one SIM. */
@Composable
fun HoursPage(sim: Int?, onBack: () -> Unit, viewModel: RulesViewModel = hiltViewModel()) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val windows = if (sim == null) draft.windows else draft.sims[sim]?.windows.orEmpty()
    RulePage(titled("Horaires", sim, viewModel), onBack, viewModel) {
        HoursEditor(windows, ofSim = sim != null, zone = it.timeZone) { next ->
            if (sim == null) viewModel.edit { d -> d.copy(windows = next) } else viewModel.editSim(sim) { d -> d.copy(windows = next) }
        }
    }
}

private val WEEK = (1..7).toSet()

@Composable
internal fun ColumnScope.HoursEditor(windows: List<WindowDraft>, ofSim: Boolean, zone: String, onChange: (List<WindowDraft>) -> Unit) {
    val context = LocalContext.current
    fun pick(initial: Int, onPicked: (Int) -> Unit) {
        TimePickerDialog(context, { _, h, m -> onPicked(h * 60 + m) }, initial / 60 % 24, initial % 60, true).show()
    }
    fun replace(i: Int, w: WindowDraft) = onChange(windows.toMutableList().also { it[i] = w })

    Group {
        GroupRow(
            "Limiter les horaires",
            detail = if (ofSim) "En plus des horaires du téléphone." else "En dehors, les messages attendent.",
            trailing = {
                Switch(
                    checked = windows.isNotEmpty(),
                    onCheckedChange = { on -> onChange(if (on) listOf(WindowDraft((1..6).toSet(), 8 * 60, 19 * 60)) else emptyList()) },
                )
            },
        )
    }
    windows.forEachIndexed { i, w ->
        Group(
            title = if (windows.size > 1) "Plage ${i + 1}" else "Jours",
            trailing = {
                if (windows.size > 1) {
                    IconButton(onClick = { onChange(windows.filterIndexed { j, _ -> j != i }) }) {
                        Icon(Icons.Outlined.Close, "Supprimer la plage ${i + 1}", Modifier.size(20.dp))
                    }
                }
            },
        ) {
            DayToggles(w.days, Modifier.padding(12.dp)) { days -> replace(i, w.copy(days = days)) }
            RowDivider()
            HourRow("De", w.start) { pick(w.start) { m -> replace(i, w.copy(start = m)) } }
            RowDivider()
            HourRow("À", w.end) { pick(w.end) { m -> replace(i, w.copy(end = m)) } }
        }
        if (w.end <= w.start && !(w.start == 0 && w.end == 0)) Note("Se termine le lendemain à ${clock(w.end)}.")
    }
    if (windows.isNotEmpty()) {
        SecondaryButton("Ajouter une autre plage", onClick = { onChange(windows + WindowDraft(WEEK, 8 * 60, 19 * 60)) })
        if (zone.isNotBlank()) Note("Heure de ${zone.substringAfterLast('/').replace('_', ' ')}.")
    }
}

@Composable
private fun HourRow(label: String, minutes: Int, onClick: () -> Unit) {
    GroupRow(
        label,
        // Not GroupRow's own click: it would add an arrow, and this opens no page.
        modifier = Modifier
            .clickable(onClickLabel = "Changer", onClick = onClick)
            .semantics(mergeDescendants = true) {},
        trailing = { Text(clock(minutes), style = MaterialTheme.typography.headlineSmall) },
    )
}

/** The seven days in one line. The last one left cannot be switched off: a slot on no day would never open. */
@Composable
private fun DayToggles(days: Set<Int>, modifier: Modifier = Modifier, onChange: (Set<Int>) -> Unit) {
    val current = days.ifEmpty { WEEK }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DAY_NAMES.forEachIndexed { i, name ->
            val day = i + 1
            val on = day in current
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                    .border(1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall)
                    .toggleable(value = on, role = Role.Checkbox) {
                        val next = if (on) current - day else current + day
                        if (next.isNotEmpty()) onChange(next)
                    }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name.first().uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Recipients
// ---------------------------------------------------------------------------

/** Which numbers this phone may write to. */
@Composable
fun RecipientsPage(sim: Int?, onBack: () -> Unit, viewModel: RulesViewModel = hiltViewModel()) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val accept = if (sim == null) draft.accept else draft.sims[sim]?.accept ?: AcceptDraft()
    RulePage(titled("Destinataires", sim, viewModel), onBack, viewModel, valid = patternError(accept.pattern) == null) {
        RecipientsEditor(accept) { next ->
            if (sim == null) viewModel.edit { d -> d.copy(accept = next) } else viewModel.editSim(sim) { d -> d.copy(accept = next) }
        }
    }
}

@Composable
internal fun ColumnScope.RecipientsEditor(value: AcceptDraft, onChange: (AcceptDraft) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    var advanced by remember(value.pattern.isNotBlank()) { mutableStateOf(value.pattern.isNotBlank()) }
    var test by remember { mutableStateOf("") }
    val error = patternError(value.pattern)
    val status = LocalStatusColors.current

    Group(title = "Pays acceptés") {
        if (value.countries.isEmpty()) GroupRow("Tous les pays", detail = "Ajoutez un pays pour refuser les autres.")
        value.countries.forEachIndexed { i, code ->
            if (i > 0) RowDivider()
            GroupRow(
                countryName(code),
                detail = CALLING_CODES[code]?.joinToString(", ") { "+$it" },
                trailing = {
                    IconButton(onClick = { onChange(value.copy(countries = value.countries - code)) }) {
                        Icon(Icons.Outlined.Close, "Retirer ${countryName(code)}", Modifier.size(20.dp))
                    }
                },
            )
        }
    }
    SecondaryButton("Ajouter un pays", onClick = { picking = true })

    Group(title = "Vérifier un numéro") {
        OutlinedTextField(
            value = test,
            onValueChange = { test = it },
            placeholder = { Text("+226 70 00 00 00") },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            supportingText = if (test.isBlank()) null else {
                {
                    // Spaces are how people write numbers, not part of them.
                    when (value.accepts(test.filterNot(Char::isWhitespace))) {
                        true -> Text("Accepté : le message partirait.", color = status.ok)
                        false -> Text("Refusé par ces règles.", color = status.bad)
                        null -> Text("Le motif n'est pas valide.", color = status.bad)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        )
    }

    if (advanced) {
        Group(title = "Motif du numéro") {
            OutlinedTextField(
                value = value.pattern,
                onValueChange = { onChange(value.copy(pattern = it)) },
                placeholder = { Text("^\\+2267", fontFamily = PlexMono) },
                isError = error != null,
                supportingText = { Text(error ?: "Expression régulière. Le numéro doit aussi être d'un pays accepté.") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = PlexMono),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            )
        }
    } else {
        TextButton(onClick = { advanced = true }) { Text("Filtrer par motif (avancé)") }
    }

    if (picking) {
        CountrySheet(
            exclude = value.countries,
            onPick = {
                onChange(value.copy(countries = (value.countries + it).sorted()))
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun CountrySheet(exclude: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val all = remember { CALLING_CODES.keys.map { it to countryName(it) }.sortedBy { it.second } }
    val q = query.trim().lowercase(Locale.FRENCH)
    val shown = all.filter { (code, name) ->
        code !in exclude && (
            q.isEmpty() || name.lowercase(Locale.FRENCH).contains(q) || code.lowercase() == q ||
                CALLING_CODES[code].orEmpty().any { ("+$it").startsWith(if (q.startsWith("+")) q else "+$q") }
            )
    }
    FormSheet(title = "Ajouter un pays", onDismiss = onDismiss, scrollable = false) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Nom ou indicatif") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )
        if (shown.isEmpty()) Note("Aucun pays pour « ${query.trim()} ».")
        LazyColumn(Modifier.heightIn(max = 440.dp)) {
            items(shown, key = { it.first }) { (code, name) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(code) }
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(
                        CALLING_CODES[code].orEmpty().joinToString(", ") { "+$it" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Limits
// ---------------------------------------------------------------------------

/** How many messages may leave, so an operator does not block the SIM. */
@Composable
fun LimitsPage(sim: Int?, onBack: () -> Unit, viewModel: RulesViewModel = hiltViewModel()) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val limits = if (sim == null) draft.limits else draft.sims[sim]?.limits ?: LimitsDraft()
    RulePage(titled("Plafonds", sim, viewModel), onBack, viewModel, valid = !limits.inverted) {
        LimitsEditor(limits, ofSim = sim != null) { next ->
            if (sim == null) viewModel.edit { d -> d.copy(limits = next) } else viewModel.editSim(sim) { d -> d.copy(limits = next) }
        }
    }
}

@Composable
internal fun ColumnScope.LimitsEditor(value: LimitsDraft, ofSim: Boolean, onChange: (LimitsDraft) -> Unit) {
    fun text(n: Int) = if (n == 0) "" else "$n"
    fun number(s: String) = s.toIntOrNull() ?: 0
    Group {
        NumberRow("Par heure", text(value.perHour), onChange = { onChange(value.copy(perHour = number(it))) })
        RowDivider()
        NumberRow("Par jour", text(value.perDay), onChange = { onChange(value.copy(perDay = number(it))) })
    }
    if (value.inverted) {
        Note("Le plafond par jour doit être au moins égal à celui par heure.", color = LocalStatusColors.current.bad)
    }
    Note(
        if (ofSim) "Au plafond, l'autre SIM prend le relais si ses règles le permettent."
        else "Toutes SIM confondues. Au plafond, les messages attendent leur tour. Une limite évite que l'opérateur bloque la SIM.",
    )
}

// ---------------------------------------------------------------------------
// One SIM
// ---------------------------------------------------------------------------

/** Whether a SIM is used, and the rules it adds to the phone's. */
@Composable
fun SimPage(sim: Int, onBack: () -> Unit, onOpen: (SettingsPage) -> Unit, viewModel: RulesViewModel = hiltViewModel()) {
    val stored by viewModel.stored.collectAsStateWithLifecycle()
    val name = viewModel.sims.firstOrNull { it.subscriptionId == sim }?.let(::simName) ?: "Carte SIM"
    val rules = stored?.simsList?.firstOrNull { it.subscriptionId == sim }
    RulePage(name, onBack, viewModel) { draft ->
        val own = draft.sims[sim] ?: SimDraft(sim)
        Group {
            GroupRow(
                "Utiliser cette SIM",
                detail = "Sinon, elle n'envoie rien.",
                trailing = { Switch(checked = !own.disabled, onCheckedChange = { on -> viewModel.editSim(sim) { it.copy(disabled = !on) } }) },
            )
        }
        if (!own.disabled) {
            Group(title = "Règles de cette SIM") {
                GroupRow(
                    "Horaires",
                    detail = rules?.availability?.windowsList?.takeIf { it.isNotEmpty() }?.let(::hoursSummary) ?: "Ceux du téléphone",
                    icon = Icons.Outlined.Schedule,
                    onClick = { onOpen(SettingsPage.Hours(sim)) },
                )
                RowDivider()
                GroupRow(
                    "Destinataires",
                    detail = rules?.accept?.takeIf { it.countriesCount > 0 || it.recipientPattern.isNotBlank() }?.let(::recipientsSummary) ?: "Ceux du téléphone",
                    icon = Icons.Outlined.Public,
                    onClick = { onOpen(SettingsPage.Recipients(sim)) },
                )
                RowDivider()
                GroupRow(
                    "Plafonds",
                    detail = rules?.limits?.takeIf { it.perHour > 0 || it.perDay > 0 }?.let(::limitsSummary) ?: "Ceux du téléphone",
                    icon = Icons.Outlined.Speed,
                    onClick = { onOpen(SettingsPage.Limits(sim)) },
                )
            }
            Note("Ces règles s'ajoutent à celles du téléphone : les deux doivent laisser passer le message.")
        }
    }
}
