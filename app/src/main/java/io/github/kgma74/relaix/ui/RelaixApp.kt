package io.github.kgma74.relaix.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.kgma74.relaix.connect.AgentService
import io.github.kgma74.relaix.jobs.JobRecord
import io.github.kgma74.relaix.ui.components.CountBadge
import io.github.kgma74.relaix.ui.enroll.EnrollmentScreen
import io.github.kgma74.relaix.ui.enroll.EnrollmentViewModel
import io.github.kgma74.relaix.ui.home.HomeScreen
import io.github.kgma74.relaix.ui.messages.MessageSheet
import io.github.kgma74.relaix.ui.messages.MessagesScreen
import io.github.kgma74.relaix.ui.pin.CodesPage
import io.github.kgma74.relaix.ui.pin.MenusPage
import io.github.kgma74.relaix.ui.pin.PinViewModel
import io.github.kgma74.relaix.ui.pin.PinsPage
import io.github.kgma74.relaix.ui.settings.AboutPage
import io.github.kgma74.relaix.ui.settings.HoursPage
import io.github.kgma74.relaix.ui.settings.LimitsPage
import io.github.kgma74.relaix.ui.settings.PermissionsPage
import io.github.kgma74.relaix.ui.settings.RecipientsPage
import io.github.kgma74.relaix.ui.settings.ServerPage
import io.github.kgma74.relaix.ui.settings.SettingsPage
import io.github.kgma74.relaix.ui.settings.SettingsScreen
import io.github.kgma74.relaix.ui.settings.SimPage
import io.github.kgma74.relaix.ui.status.StatusViewModel

internal enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Phone("phone", "Téléphone", Icons.Outlined.PhoneAndroid),
    Messages("messages", "Messages", Icons.AutoMirrored.Outlined.Chat),
    Settings("settings", "Réglages", Icons.Outlined.Tune),
}

/**
 * Picks between enrollment and the running app, and owns the service
 * lifecycle.
 *
 * The start/stop decision lives here and nowhere else: scattering it into a
 * screen is what previously stopped the service on first composition and
 * crashed the process.
 */
@Composable
fun RelaixApp(
    modifier: Modifier = Modifier,
    viewModel: EnrollmentViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Gated on identityLoaded: before the store answers, "no device id" only
    // means "not read yet", and stopping on that kills a service the system
    // may have just restarted, before it can call startForeground.
    LaunchedEffect(state.identityLoaded, state.enrolledDeviceId) {
        if (!state.identityLoaded) return@LaunchedEffect
        if (state.enrolledDeviceId != null) AgentService.start(context)
        else AgentService.stop(context)
    }

    if (state.enrolledDeviceId != null) {
        EnrolledApp(modifier = modifier)
    } else {
        EnrollmentScreen(modifier = modifier, viewModel = viewModel)
    }
}

private const val SIM = "sim"
private const val NO_SIM = -1

private fun SettingsPage.route(): String = when (this) {
    is SettingsPage.Hours -> "settings/hours?$SIM=${sim ?: NO_SIM}"
    is SettingsPage.Recipients -> "settings/recipients?$SIM=${sim ?: NO_SIM}"
    is SettingsPage.Limits -> "settings/limits?$SIM=${sim ?: NO_SIM}"
    is SettingsPage.Sim -> "settings/sim?$SIM=$sim"
    SettingsPage.Codes -> "settings/codes"
    SettingsPage.Pins -> "settings/pins"
    SettingsPage.Menus -> "settings/menus"
    SettingsPage.Permissions -> "settings/permissions"
    SettingsPage.Server -> "settings/server"
    SettingsPage.About -> "settings/about"
}

@Composable
private fun EnrolledApp(
    modifier: Modifier = Modifier,
    statusViewModel: StatusViewModel = hiltViewModel(),
    pinViewModel: PinViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val route = navController.currentBackStackEntryAsState().value?.destination?.route
    val pending by pinViewModel.pending.collectAsStateWithLifecycle()
    val sims by statusViewModel.sims.collectAsStateWithLifecycle()
    var opened by remember { mutableStateOf<JobRecord?>(null) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        // On the tabs only: a page opened from one has its own way back, and its button at the bottom.
        bottomBar = {
            if (route == null || Tab.entries.any { it.route == route }) {
                TabBar(current = route, toReview = pending.size, onSelect = { navController.openTab(it) })
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Tab.Phone.route,
            modifier = Modifier.padding(padding),
            // Tabs are peers: they cross-fade. A page slides in from where its row pointed.
            enterTransition = { if (targetState.isPage()) slideInHorizontally(tween(220)) { it / 5 } + fadeIn(tween(220)) else fadeIn(tween(160)) },
            exitTransition = { fadeOut(tween(120)) },
            popEnterTransition = { fadeIn(tween(160)) },
            popExitTransition = { if (initialState.isPage()) slideOutHorizontally(tween(200)) { it / 5 } + fadeOut(tween(160)) else fadeOut(tween(120)) },
        ) {
            fun open(page: SettingsPage) = navController.navigate(page.route()) { launchSingleTop = true }
            // Never past the last tab: a second tap while the page is leaving would empty the stack.
            fun back() {
                if (navController.previousBackStackEntry != null) navController.popBackStack()
            }

            page(Tab.Phone.route) {
                HomeScreen(
                    statusViewModel,
                    onSeeMessages = { navController.openTab(Tab.Messages) },
                    onOpenMessage = { opened = it },
                    onLinkAgain = { open(SettingsPage.Server) },
                )
            }
            page(Tab.Messages.route) { MessagesScreen(statusViewModel, onOpen = { opened = it }) }
            page(Tab.Settings.route) { SettingsScreen(statusViewModel, pinViewModel, onOpen = ::open) }

            simPage("settings/hours") { HoursPage(it, ::back) }
            simPage("settings/recipients") { RecipientsPage(it, ::back) }
            simPage("settings/limits") { LimitsPage(it, ::back) }
            simPage("settings/sim") { sim -> if (sim != null) SimPage(sim, ::back, ::open) }
            page("settings/codes") { CodesPage(pinViewModel, ::back) }
            page("settings/pins") { PinsPage(pinViewModel, ::back) }
            page("settings/menus") { MenusPage(pinViewModel, ::back) }
            page("settings/permissions") { PermissionsPage(::back) }
            page("settings/server") { ServerPage(statusViewModel, ::back) }
            page("settings/about") { AboutPage(statusViewModel, ::back) }
        }
    }

    opened?.let { MessageSheet(it, sims, onDismiss = { opened = null }) }
}

@Composable
internal fun TabBar(current: String?, toReview: Int, onSelect: (Tab) -> Unit) {
    val hairline = MaterialTheme.colorScheme.outlineVariant
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = Modifier.drawBehind { drawLine(hairline, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) },
    ) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = current == tab.route || (current == null && tab == Tab.Phone),
                onClick = { onSelect(tab) },
                // The label names the tab: an icon description too would be read twice.
                icon = {
                    BadgedBox(badge = { if (tab == Tab.Settings && toReview > 0) CountBadge(toReview, Modifier.offset(x = 6.dp)) }) {
                        Icon(tab.icon, contentDescription = null)
                    }
                },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSurface,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            )
        }
    }
}

private fun NavHostController.openTab(tab: Tab) = navigate(tab.route) {
    // One entry per tab, however many times each is tapped.
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private fun NavBackStackEntry.isPage(): Boolean = destination.route?.startsWith("settings/") == true

private fun NavGraphBuilder.page(route: String, content: @Composable () -> Unit) =
    composable(route) { ContentWidth(content) }

/** A page of rules, for the phone or for the SIM its route names. */
private fun NavGraphBuilder.simPage(route: String, content: @Composable (Int?) -> Unit) = composable(
    "$route?$SIM={$SIM}",
    arguments = listOf(navArgument(SIM) { type = NavType.IntType; defaultValue = NO_SIM }),
) { entry ->
    val sim = entry.arguments?.getInt(SIM, NO_SIM)?.takeIf { it != NO_SIM }
    ContentWidth { content(sim) }
}

/** A column centred and capped on a tablet or in landscape. In portrait it changes nothing. */
@Composable
private fun ContentWidth(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) { content() }
    }
}
