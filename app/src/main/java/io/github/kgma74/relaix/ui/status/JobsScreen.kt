package io.github.kgma74.relaix.ui.status

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kgma74.relaix.jobs.JobRecord
import io.github.kgma74.relaix.jobs.JobState
import io.github.kgma74.relaix.ui.components.EmptyState
import io.github.kgma74.relaix.ui.components.ListCard
import io.github.kgma74.relaix.ui.components.PageHeader
import io.github.kgma74.relaix.ui.components.RowDivider
import io.github.kgma74.relaix.ui.components.SegmentedControl
import io.github.kgma74.relaix.ui.components.SectionCard
import io.github.kgma74.relaix.ui.components.StatTile
import io.github.kgma74.relaix.ui.components.StatusChip
import io.github.kgma74.relaix.ui.theme.PlexMono
import io.github.kgma74.relaix.ui.theme.LocalStatusColors
import io.github.kgma74.relaix.ui.theme.soft
import smsgateway.v1.Device
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Everything this handset has been asked to send, newest first.
 *
 * The platform error code is on screen and not only in a log: it is the
 * string automation matches on, and it is the first thing anyone asks for
 * when a message did not arrive.
 */
private enum class JobFilter(val label: String) {
    All("Tous"),
    Sent("Envoyés"),
    Failed("Échecs"),
    ;

    fun accepts(state: JobState): Boolean = when (this) {
        All -> true
        Sent -> state == JobState.SENT || state == JobState.DELIVERED
        Failed -> state == JobState.FAILED || state == JobState.CANCELLED
    }
}

@Composable
fun JobsScreen(
    modifier: Modifier = Modifier,
    viewModel: StatusViewModel = hiltViewModel(),
) {
    // Not delegated: null (the ledger has not answered yet) has to smart-cast.
    val jobs = viewModel.recentJobs.collectAsStateWithLifecycle().value
    val limit by viewModel.jobLimit.collectAsStateWithLifecycle()
    val sims by viewModel.sims.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(JobFilter.All) }

    val shown = jobs.orEmpty().filter { filter.accepts(it.status) }
    val failed = jobs.orEmpty().count { it.status == JobState.FAILED }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
    ) {
        item { PageHeader("Envois", "Les messages que la passerelle a confiés à ce téléphone.") }

        // A spinner, not "Aucun envoi", for the instant before the ledger
        // answers: an empty state that flashes and then fills reads as a bug.
        if (jobs == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
            return@LazyColumn
        }

        if (jobs.isEmpty()) {
            item {
                SectionCard {
                    EmptyState(
                        icon = Icons.AutoMirrored.Filled.Message,
                        title = "Aucun envoi",
                        detail = "Les messages confiés à ce téléphone apparaîtront ici.",
                    )
                }
            }
            return@LazyColumn
        }

        item { Summary(total = jobs.size, limit = limit, failed = failed) }

        // Failures are what an operator opens this screen for, so the filter
        // sits above the list rather than behind a menu.
        item {
            SegmentedControl(
                options = JobFilter.entries.map { it to it.label },
                selected = filter,
                onSelect = { filter = it },
            )
        }

        item {
            ListCard(
                title = "Derniers messages",
                trailing = {
                    Text(
                        "${shown.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            ) {
                if (shown.isEmpty()) {
                    EmptyState(
                        icon = Icons.AutoMirrored.Filled.Message,
                        title = "Rien ici",
                        detail = "Aucun envoi ne correspond à ce filtre.",
                    )
                } else {
                    Column {
                        shown.forEachIndexed { i, job ->
                            if (i > 0) RowDivider()
                            JobRow(job, sims)
                        }
                    }
                }
            }
        }

        if (jobs.size >= limit) {
            item {
                OutlinedButton(onClick = viewModel::showOlderJobs, modifier = Modifier.fillMaxWidth()) {
                    Text("Afficher les messages plus anciens")
                }
            }
        }
    }
}

/**
 * Counts first: "how many, and how many went wrong" is the question, and
 * scrolling a list to answer it is work the screen should have done.
 */
@Composable
private fun Summary(total: Int, limit: Int, failed: Int) {
    val status = LocalStatusColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatTile(
            label = "Envois récents",
            value = "$total",
            icon = Icons.AutoMirrored.Filled.Message,
            // Read page by page: say so only while there may be more.
            hint = if (total >= limit) "les $limit derniers" else null,
            modifier = Modifier.weight(1f),
        )
        StatTile(
            label = "Échecs",
            value = "$failed",
            icon = Icons.Default.ErrorOutline,
            accent = if (failed > 0) status.bad else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun JobRow(job: JobRecord, sims: List<Device.SimInfo>) {
    val status = LocalStatusColors.current
    val colour = colourFor(job.status, status.ok, status.waiting, status.bad)

    run {
        Column(
            // One TalkBack stop per message: recipient, state, time, parts.
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    job.recipient,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = PlexMono,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                StatusChip(labelFor(job.status), colour, ongoing = !job.status.isTerminal)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    timestamp(job.completedAtMillis ?: job.receivedAtMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val meta = listOfNotNull(
                    // Parts are what the carrier bills, so they belong next to
                    // the outcome rather than hidden in a detail view.
                    job.partsSent.takeIf { it > 0 }?.let { "$it part" + if (it > 1) "s" else "" },
                    job.subscriptionId.takeIf { it > 0 }?.let { id -> simSlot(id, sims) },
                ).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (job.errorCode.isNotBlank() || job.errorMessage.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(soft(status.bad, 0.10f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (job.errorCode.isNotBlank()) {
                        Text(
                            job.errorCode,
                            style = MaterialTheme.typography.labelMedium,
                            color = status.bad,
                            fontFamily = PlexMono,
                        )
                    }
                    if (job.errorMessage.isNotBlank()) {
                        Text(
                            job.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The slot the job went out on, as the overview names it. The ledger keeps
 * the subscription id, which Android numbers on its own and which is not a
 * slot: subscription 3 is often SIM 1.
 */
private fun simSlot(subscriptionId: Int, sims: List<Device.SimInfo>): String? {
    // No inventory (not read yet, or no READ_PHONE_STATE): say nothing
    // rather than call every SIM removed.
    if (sims.isEmpty()) return null
    val sim = sims.firstOrNull { it.subscriptionId == subscriptionId } ?: return "SIM retirée"
    return "SIM ${sim.slotIndex + 1}"
}

private fun colourFor(state: JobState, ok: Color, waiting: Color, bad: Color): Color =
    when (state) {
        JobState.SENT, JobState.DELIVERED -> ok
        JobState.FAILED -> bad
        // Cancelled is a decision, not a fault: quiet, not red.
        JobState.CANCELLED -> waiting
        JobState.ACCEPTED, JobState.SENDING -> waiting
    }

private fun labelFor(state: JobState): String = when (state) {
    JobState.ACCEPTED -> "Reçu"
    JobState.SENDING -> "Envoi…"
    JobState.SENT -> "Envoyé"
    JobState.DELIVERED -> "Délivré"
    JobState.FAILED -> "Échoué"
    JobState.CANCELLED -> "Annulé"
}

private fun timestamp(millis: Long): String =
    SimpleDateFormat("d MMM · HH:mm:ss", Locale.getDefault()).format(Date(millis))
