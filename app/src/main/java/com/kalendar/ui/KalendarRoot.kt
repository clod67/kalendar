package com.kalendar.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material.icons.rounded.Groups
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kalendar.AppContainer
import com.kalendar.core.attestation.AttestationDecision
import com.kalendar.core.attestation.IntegrityGateState
import com.kalendar.ui.calendar.CalendarScreen
import com.kalendar.ui.integrity.AttestationSplash
import com.kalendar.ui.integrity.IntegrityBlockedScreen
import com.kalendar.ui.plans.PlansScreen
import com.kalendar.ui.security.SecurityScreen
import com.kalendar.ui.team.TeamScreen
import com.kalendar.ui.theme.Ink
import com.kalendar.ui.theme.Mint
import com.kalendar.ui.theme.SurfaceDeep
import com.kalendar.ui.theme.TextMuted
import com.kalendar.ui.theme.Violet

private enum class Tab(val label: String, val icon: ImageVector) {
    CALENDAR("Calendar", Icons.Rounded.CalendarMonth),
    TEAM("Team", Icons.Rounded.Groups),
    PLANS("Plans", Icons.Rounded.WorkspacePremium),
    SECURITY("Security", Icons.Rounded.Shield),
}

@Composable
fun KalendarRoot(container: AppContainer) {
    val gateState by container.integrityGate.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        container.integrityGate.verify()
    }

    when (val state = gateState) {
        IntegrityGateState.Idle, IntegrityGateState.Checking -> AttestationSplash()

        is IntegrityGateState.Blocked -> IntegrityBlockedScreen(
            decision = state.decision,
            policy = container.policy,
            onRetry = { container.integrityGate.retry() },
        )

        is IntegrityGateState.Allowed -> MainScaffold(container, state.decision)
    }
}

@Composable
private fun MainScaffold(container: AppContainer, decision: AttestationDecision) {
    var tab by remember { mutableStateOf(Tab.CALENDAR) }
    val factory = remember(container) { AppViewModelFactory(container) }

    Scaffold(
        containerColor = Ink,
        bottomBar = {
            NavigationBar(containerColor = SurfaceDeep, tonalElevation = 0.dp) {
                Tab.entries.forEach { entry ->
                    NavigationBarItem(
                        selected = tab == entry,
                        onClick = { tab = entry },
                        icon = { Icon(entry.icon, contentDescription = entry.label) },
                        label = {
                            Text(entry.label, style = MaterialTheme.typography.labelSmall)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Ink,
                            selectedTextColor = Violet,
                            indicatorColor = Violet,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            Crossfade(targetState = tab, label = "tab") { current ->
                when (current) {
                    Tab.CALENDAR -> {
                        val viewModel: CalendarViewModel = viewModel(factory = factory)
                        val state by viewModel.state.collectAsStateWithLifecycle()
                        CalendarScreen(
                            state = state,
                            onPreviousMonth = viewModel::previousMonth,
                            onNextMonth = viewModel::nextMonth,
                            onToday = viewModel::goToToday,
                            onSelectDate = viewModel::select,
                            onCreateEvent = viewModel::createEvent,
                            onDeleteEvent = viewModel::deleteEvent,
                        )
                    }

                    Tab.TEAM -> {
                        val viewModel: TeamViewModel = viewModel(factory = factory)
                        val state by viewModel.state.collectAsStateWithLifecycle()
                        TeamScreen(
                            state = state,
                            onInvite = viewModel::invite,
                            onChangeRole = viewModel::changeRole,
                            onClearMessage = viewModel::clearMessage,
                        )
                    }

                    Tab.PLANS -> {
                        val viewModel: PlansViewModel = viewModel(factory = factory)
                        val state by viewModel.state.collectAsStateWithLifecycle()
                        PlansScreen(
                            state = state,
                            onCycleChange = viewModel::setCycle,
                            onUpgrade = viewModel::upgradeTo,
                            onCheckRoot = viewModel::checkRootPromo,
                            onDismissFeedback = viewModel::dismissPromoFeedback,
                        )
                    }

                    Tab.SECURITY -> SecurityScreen(
                        decision = decision,
                        policy = container.policy,
                        isStrictBuild = container.isStrictBuild,
                        onRetry = { container.integrityGate.retry() },
                    )
                }
            }
        }
    }
}
