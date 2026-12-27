package io.github.kgma74.relaix.ui.messages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kgma74.relaix.jobs.JobRecord
import io.github.kgma74.relaix.jobs.JobState
import io.github.kgma74.relaix.ui.components.FilterPill
import io.github.kgma74.relaix.ui.components.FormSheet
import io.github.kgma74.relaix.ui.components.Group
import io.github.kgma74.relaix.ui.components.GroupRow
import io.github.kgma74.relaix.ui.components.Note
import io.github.kgma74.relaix.ui.components.PagePadding
import io.github.kgma74.relaix.ui.components.PageTitle
import io.github.kgma74.relaix.ui.components.RowDivider
import io.github.kgma74.relaix.ui.components.SecondaryButton
import io.github.kgma74.relaix.ui.status.StatusViewModel
import io.github.kgma74.relaix.ui.theme.PlexMono
import smsgateway.v1.Device

internal enum class MessageFilter {
    All,
    Sent,
    Failed,
    ;

    fun accepts(state: JobState): Boolean = when (this) {
        All -> true
        Sent -> state == JobState.SENT || state == JobState.DELIVERED
        Failed -> state == JobState.FAILED
    }
}

/** Everything this phone was asked to send, newest first, day by day. */
@Composable
fun MessagesScreen(viewModel: StatusViewModel, onOpen: (JobRecord) -> Unit, modifier: Modifier = Modifier) {
    val jobs by viewModel.recentJobs.collectAsStateWithLifecycle()
    val limit by viewModel.jobLimit.collectAsStateWithLifecycle()
    val sims by viewModel.sims.collectAsStateWithLifecycle()
    MessagesContent(jobs, sims, hasOlder = (jobs?.size ?: 0) >= limit, onOlder = viewModel::showOlderJobs, onOpen = onOpen, modifier = modifier)
}

@Composable
internal fun MessagesContent(
    jobs: List<JobRecord>?,
    sims: List<Device.SimInfo>,
    hasOlder: Boolean,
    onOlder: () -> Unit,
    onOpen: (JobRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    var filter by rememberSaveable { mutableStateOf(MessageFilter.All) }
    val failed = jobs.orEmpty().count { it.status == JobState.FAILED }
    val days = byDay(jobs.orEmpty().filter { filter.accepts(it.status) }).toList()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = PagePadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        item(key = "title") { PageTitle("Messages") }
        if (jobs == null) {
            // Not "aucun message": the ledger has not answered yet.
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
            return@LazyColumn
        }
        if (jobs.isEmpty()) {
            item(key = "empty") {
                Note("Les messages que ce téléphone envoie apparaîtront ici. Le premier part depuis la console, page Envoyer.")
            }
            return@LazyColumn
        }
        item(key = "filters") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterPill("Tous", filter == MessageFilter.All) { filter = MessageFilter.All }
                FilterPill("Envoyés", filter == MessageFilter.Sent) { filter = MessageFilter.Sent }
                FilterPill(if (failed > 0) "Échoués, $failed" else "Échoués", filter == MessageFilter.Failed) { filter = MessageFilter.Failed }
            }
        }
        if (days.isEmpty()) {
            item(key = "none") {
                Note(if (filter == MessageFilter.Failed) "Aucun échec parmi les messages affichés." else "Aucun message envoyé parmi ceux affichés.")
            }
        }
        items(days, key = { it.first.toString() }) { (day, list) ->
            Group(title = dayText(day)) {
                list.forEachIndexed { i, job ->
                    if (i > 0) RowDivider()
                    MessageRow(job, sims, time = hourText(job.lastMillis()), onClick = { onOpen(job) })
                }
            }
        }
        if (hasOlder) {
            item(key = "older") {
                SecondaryButton("Afficher les messages plus anciens", onClick = onOlder, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** A message on one row: to whom, and what became of it. */
@Composable
internal fun MessageRow(job: JobRecord, sims: List<Device.SimInfo>, time: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            // One stop for TalkBack: the number, the state, the time.
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                recipientText(job),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = if (job.recipient.isBlank()) null else PlexMono,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val detail = messageDetail(job, sims)
            if (detail.isNotEmpty()) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stateText(job.status), style = MaterialTheme.typography.labelMedium, color = stateColor(job.status))
            Text(time, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Everything the phone knows about one message. Its text is not kept here. */
@Composable
internal fun MessageSheet(job: JobRecord, sims: List<Device.SimInfo>, onDismiss: () -> Unit) {
    FormSheet(title = recipientText(job), onDismiss = onDismiss) {
        Group {
            GroupRow("État", trailing = { Text(stateText(job.status), style = MaterialTheme.typography.titleMedium, color = stateColor(job.status)) })
            if (job.status == JobState.FAILED) {
                RowDivider()
                // The raw code too: it is the string the console and the API show.
                GroupRow(failureText(job.errorCode), detail = job.errorCode.ifBlank { null })
            }
            val sim = messageDetail(job.copy(status = JobState.SENT, partsSent = 0), sims)
            if (sim.isNotEmpty()) {
                RowDivider()
                GroupRow("Carte SIM", trailing = { Text(sim, style = MaterialTheme.typography.bodyLarge) })
            }
            if (job.partsSent > 0) {
                RowDivider()
                GroupRow("SMS facturés", trailing = { Text("${job.partsSent}", style = MaterialTheme.typography.bodyLarge) })
            }
            RowDivider()
            GroupRow("Reçu du serveur", trailing = { Text(fullTime(job.receivedAtMillis), style = MaterialTheme.typography.bodyLarge) })
            job.completedAtMillis?.let {
                RowDivider()
                GroupRow("Terminé", trailing = { Text(fullTime(it), style = MaterialTheme.typography.bodyLarge) })
            }
        }
        Note("Le texte du message n'est pas gardé sur ce téléphone. Il se lit dans la console.")
    }
}
