package io.github.kgma74.relaix.ui.status

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kgma74.relaix.config.EndpointStore
import io.github.kgma74.relaix.config.ServerEndpoint
import io.github.kgma74.relaix.connect.ConnectionManager
import io.github.kgma74.relaix.connect.ConnectionState
import io.github.kgma74.relaix.health.BatteryState
import io.github.kgma74.relaix.health.HealthProvider
import io.github.kgma74.relaix.health.SimProvider
import io.github.kgma74.relaix.jobs.JobDao
import io.github.kgma74.relaix.jobs.JobProcessor
import io.github.kgma74.relaix.jobs.JobRecord
import io.github.kgma74.relaix.policy.PolicyStore
import io.github.kgma74.relaix.security.DeviceIdentityStore
import io.github.kgma74.relaix.update.Update
import io.github.kgma74.relaix.update.UpdateChecker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import smsgateway.v1.Device
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class StatusViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val identityStore: DeviceIdentityStore,
    private val healthProvider: HealthProvider,
    private val jobProcessor: JobProcessor,
    private val simProvider: SimProvider,
    private val endpointStore: EndpointStore,
    private val policyStore: PolicyStore,
    private val connectionManager: ConnectionManager,
    jobDao: JobDao,
) : ViewModel() {

    val connection: StateFlow<ConnectionState> = connectionManager.state

    val deviceId: StateFlow<String?> = identityStore.deviceId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _jobLimit = MutableStateFlow(JOBS_PAGE)

    /** How many jobs [recentJobs] reads at most. */
    val jobLimit: StateFlow<Int> = _jobLimit

    /** Null until the ledger has answered once: loading, not "no jobs". */
    @OptIn(ExperimentalCoroutinesApi::class)
    val recentJobs: StateFlow<List<JobRecord>?> = _jobLimit
        .flatMapLatest { jobDao.recent(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Reads one more page of the ledger. */
    fun showOlderJobs() {
        _jobLimit.update { it + JOBS_PAGE }
    }

    val endpoint: StateFlow<ServerEndpoint?> = endpointStore.endpoint
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // What the scheduler decides readiness on, as of the last poll. When it
    // moves — most often a permission granted from the overview or from
    // system settings — the server hears it now, not at the next heartbeat.
    private var lastReadiness: Readiness? = null

    /**
     * Health and the SIMs' identity (slot, carrier, number), read together
     * every few seconds while a screen shows them.
     *
     * Polled rather than pushed: HealthProvider reads on demand by design, and
     * the screen only needs to look right while someone is watching it. The
     * heartbeat remains the source of truth for the server. A cold flow shared
     * WhileSubscribed, so every screen that holds this ViewModel no longer
     * runs its own loop, and none runs while the app is in the background.
     */
    private val snapshots: StateFlow<Snapshot?> = flow {
        while (true) {
            // sentLastHour has to be passed in, exactly as the heartbeat does
            // it: snapshot() defaults it to zero, and a screen showing
            // "0 parts" while the server was told "3" would send an operator
            // hunting for a bug that is not there. Same for the per-SIM
            // breakdown.
            val health = healthProvider.snapshot(
                jobProcessor.sentLastHour(),
                jobProcessor.sentLastHourBySubscription(),
            )
            val readiness = Readiness(health)
            val previous = lastReadiness
            if (previous != null && readiness != previous) {
                connectionManager.heartbeatNow()
            }
            lastReadiness = readiness
            val midnight = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            emit(Snapshot(health, simProvider.sims(), jobDao.sentSince(midnight)))
            delay(REFRESH_MILLIS)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val health: StateFlow<Device.DeviceHealth?> = snapshots
        .map { it?.health }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val sims: StateFlow<List<Device.SimInfo>> = snapshots
        .map { it?.sims.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sentToday: StateFlow<Int> = snapshots
        .map { it?.sentToday ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** The rules in force, as the server last sent them. */
    val policy: StateFlow<Device.DevicePolicy?> = policyStore.policy
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The running version of the app, as the package says. */
    val appVersion: String = UpdateChecker.current(context)

    /**
     * A newer release, asked of GitHub once for the life of this ViewModel
     * rather than on every visit to the tab: the unauthenticated API allows
     * 60 calls an hour per address, which a fleet behind one NAT shares.
     */
    val update: StateFlow<Update?> = flow { emit(UpdateChecker.check(context)) }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    /**
     * Leaves the fleet, then drops the enrollment and the server it pointed at.
     *
     * The server is told first, while the token still exists, so the device
     * disappears from the dashboard instead of lingering there offline; if the
     * phone is not connected that step is skipped and the operator removes it
     * by hand. Clearing the identity is what sends RelaixApp back to
     * enrollment and stops the service; the endpoint goes too, so the next
     * enrollment cannot inherit the old one.
     */
    fun forget() {
        viewModelScope.launch {
            connectionManager.leave()
            // Identity last: clearing it swaps the screen, which clears this
            // ViewModel and would cancel anything still queued after it.
            endpointStore.clear()
            policyStore.clear()
            identityStore.clear()
        }
    }

    private data class Snapshot(
        val health: Device.DeviceHealth,
        val sims: List<Device.SimInfo>,
        val sentToday: Int,
    )

    private data class Readiness(
        val permissionsOk: Boolean,
        val simReady: Boolean,
        val hasSignal: Boolean,
        val sims: Int,
        val battery: BatteryState,
    ) {
        constructor(h: Device.DeviceHealth) :
            this(
                h.permissionsOk,
                h.simReady,
                h.signalStrength > 0,
                h.simsCount,
                BatteryState.of(h.batteryLevel, h.isCharging),
            )
    }

    private companion object {
        const val REFRESH_MILLIS = 5_000L
        const val JOBS_PAGE = 50
    }
}
