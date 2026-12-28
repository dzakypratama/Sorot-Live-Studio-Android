package com.sorot.studio.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.PreferencesRepository
import com.sorot.studio.feature.analytics.AnalyticsHistoryScreen
import com.sorot.studio.feature.analytics.BroadcastSummaryScreen
import com.sorot.studio.feature.auth.AccountSettingsSection
import com.sorot.studio.feature.auth.AuthViewModel
import com.sorot.studio.feature.auth.DeleteAccountDialog
import com.sorot.studio.feature.auth.TikTokAuthScreen
import com.sorot.studio.feature.broadcast.LiveBroadcastScreen
import com.sorot.studio.feature.onboarding.OnboardingScreen
import com.sorot.studio.feature.prelive.PreLiveStudioScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class RootSessionState(
    val session: AuthSession? = null,
    val onboardingCompleted: Boolean = false,
    val reducedMotion: Boolean = false,
)

@HiltViewModel
class RootSessionViewModel @Inject constructor(
    authRepository: AuthRepository,
    preferencesRepository: PreferencesRepository,
) : ViewModel() {
    val state: StateFlow<RootSessionState> = combine(
        authRepository.sessionFlow,
        preferencesRepository.preferencesFlow,
    ) { session, prefs ->
        RootSessionState(
            session = session,
            onboardingCompleted = prefs.onboardingCompleted,
            reducedMotion = prefs.reducedMotionPreferred,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RootSessionState(),
    )
}

object SorotRoutes {
    const val AUTH = "auth"
    const val ONBOARDING = "onboarding"
    const val STUDIO_HUB = "studio_hub"
    const val LIVE_BROADCAST = "live_broadcast"
    const val SUMMARY = "summary/{summaryId}"

    fun summary(summaryId: String) = "summary/$summaryId"
}

@Composable
fun SorotNavHost(rootState: RootSessionState) {
    val navController = rememberNavController()
    val startDestination = when {
        rootState.session == null -> SorotRoutes.AUTH
        !rootState.onboardingCompleted -> SorotRoutes.ONBOARDING
        else -> SorotRoutes.STUDIO_HUB
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable(SorotRoutes.AUTH) {
            TikTokAuthScreen(
                onAuthenticated = {
                    val target = if (rootState.onboardingCompleted) {
                        SorotRoutes.STUDIO_HUB
                    } else {
                        SorotRoutes.ONBOARDING
                    }
                    navController.navigate(target) {
                        popUpTo(SorotRoutes.AUTH) { inclusive = true }
                    }
                },
            )
        }

        composable(SorotRoutes.ONBOARDING) {
            OnboardingScreen(
                onFinished = {
                    navController.navigate(SorotRoutes.STUDIO_HUB) {
                        popUpTo(SorotRoutes.ONBOARDING) { inclusive = true }
                    }
                },
            )
        }

        composable(SorotRoutes.STUDIO_HUB) {
            StudioHubScreen(
                session = rootState.session,
                onGoLive = { navController.navigate(SorotRoutes.LIVE_BROADCAST) },
                onOpenSummary = { id -> navController.navigate(SorotRoutes.summary(id)) },
                onSignedOut = {
                    navController.navigate(SorotRoutes.AUTH) {
                        popUpTo(SorotRoutes.STUDIO_HUB) { inclusive = true }
                    }
                },
            )
        }

        composable(SorotRoutes.LIVE_BROADCAST) {
            LiveBroadcastScreen(
                onBroadcastEnded = { summaryId ->
                    navController.navigate(SorotRoutes.summary(summaryId)) {
                        popUpTo(SorotRoutes.LIVE_BROADCAST) { inclusive = true }
                    }
                },
            )
        }

        composable(
            route = SorotRoutes.SUMMARY,
            arguments = listOf(navArgument("summaryId") { type = NavType.StringType }),
        ) { entry ->
            val summaryId = entry.arguments?.getString("summaryId").orEmpty()
            BroadcastSummaryScreen(
                summaryId = summaryId,
                onDone = {
                    navController.navigate(SorotRoutes.STUDIO_HUB) {
                        popUpTo(SorotRoutes.STUDIO_HUB) { inclusive = true }
                    }
                },
            )
        }
    }
}

@Composable
private fun StudioHubScreen(
    session: AuthSession?,
    onGoLive: () -> Unit,
    onOpenSummary: (String) -> Unit,
    onSignedOut: () -> Unit,
    authViewModel: AuthViewModel = hiltViewModel(),
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = SorotColors.ObsidianSlate,
        bottomBar = {
            NavigationBar(containerColor = SorotColors.GraphiteCard) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Videocam, contentDescription = "Studio") },
                    label = { Text("Studio") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.BarChart, contentDescription = "Analitik") },
                    label = { Text("Analitik") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Person, contentDescription = "Akun") },
                    label = { Text("Akun") },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            when (selectedTab) {
                0 -> PreLiveStudioScreen(
                    onGoLive = onGoLive,
                    onRecoverUnfinished = onOpenSummary,
                )
                1 -> AnalyticsHistoryScreen(onOpenSummary = onOpenSummary)
                2 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(SorotColors.ObsidianSlate)
                            .statusBarsPadding()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = "Akun Kreator TikTok",
                            style = MaterialTheme.typography.headlineMedium,
                            color = SorotColors.CloudWhite,
                        )
                        if (session != null) {
                            AccountSettingsSection(
                                session = session,
                                onSignOut = {
                                    authViewModel.signOut()
                                    onSignedOut()
                                },
                                onRequestDelete = { authViewModel.requestDeleteAccountDialog(true) },
                            )
                        }
                    }
                    if (authState.showDeleteDialog) {
                        DeleteAccountDialog(
                            onDismiss = { authViewModel.requestDeleteAccountDialog(false) },
                            onConfirmDelete = {
                                authViewModel.confirmDeleteAccount()
                                onSignedOut()
                            },
                        )
                    }
                }
            }
        }
    }
}
