package com.sorot.studio.feature.prelive

import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.domain.model.AuthMode
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.model.StreamDestination
import com.sorot.studio.core.domain.model.TikTokUserProfile
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.BroadcastHistoryRepository
import com.sorot.studio.core.domain.repository.CredentialRepository
import com.sorot.studio.core.domain.repository.ModerationRepository
import com.sorot.studio.core.domain.repository.PreferencesRepository
import com.sorot.studio.core.domain.repository.UserPreferences
import com.sorot.studio.core.domain.state.ActiveBroadcastConfigHolder
import com.sorot.studio.core.domain.state.StudioWorkspaceController
import com.sorot.studio.core.domain.usecase.CalculateHourlyDataUsageUseCase
import com.sorot.studio.core.domain.usecase.FilterCommentUseCase
import com.sorot.studio.core.domain.usecase.StartBroadcastUseCase
import com.sorot.studio.core.domain.usecase.ValidatePreLiveConfigUseCase
import com.sorot.studio.core.domain.usecase.ValidateTikTokRtmpCredentialsUseCase
import com.sorot.studio.core.media.FakeLiveStreamEngine
import com.sorot.studio.core.media.ProcessStatsSampler
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

class PreLiveViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `saves validated TikTok RTMP destination into encrypted credential repo`() = runTest {
        val authRepo = mockk<AuthRepository>()
        val credRepo = mockk<CredentialRepository>(relaxed = true)
        val historyRepo = mockk<BroadcastHistoryRepository>()
        val modRepo = mockk<ModerationRepository>()
        val prefsRepo = mockk<PreferencesRepository>(relaxed = true)

        coEvery { authRepo.getCurrentSession() } returns AuthSession(
            user = TikTokUserProfile("open-1", "Tester", "tester"),
            accessToken = "a",
            refreshToken = "r",
            expiresAtEpochMs = Long.MAX_VALUE,
            authMode = AuthMode.DEBUG_DEMO,
        )
        coEvery { credRepo.loadTikTokDestination("open-1") } returns null
        coEvery { historyRepo.findUnfinishedBroadcast("open-1") } returns null
        every { modRepo.observeBlockedKeywords() } returns flowOf(emptyList())
        every { prefsRepo.preferencesFlow } returns flowOf(UserPreferences())

        val validator = ValidateTikTokRtmpCredentialsUseCase()
        val vm = PreLiveViewModel(
            streamEngine = FakeLiveStreamEngine(),
            workspaceController = StudioWorkspaceController(),
            authRepository = authRepo,
            credentialRepository = credRepo,
            historyRepository = historyRepo,
            moderationRepository = modRepo,
            preferencesRepository = prefsRepo,
            validateTikTokRtmpCredentialsUseCase = validator,
            startBroadcastUseCase = StartBroadcastUseCase(
                ValidatePreLiveConfigUseCase(FilterCommentUseCase(), validator),
            ),
            calculateHourlyDataUsageUseCase = CalculateHourlyDataUsageUseCase(),
            activeBroadcastConfigHolder = ActiveBroadcastConfigHolder(),
            processStatsSampler = ProcessStatsSampler(),
            isDebugBuild = true,
        )
        advanceUntilIdle()

        vm.onServerUrlChanged("rtmps://push.tiktokcdn.com/live")
        vm.onStreamKeyChanged("stream-abcdef123456")
        vm.saveTikTokDestination()
        advanceUntilIdle()

        coVerify {
            credRepo.saveTikTokDestination(
                "open-1",
                StreamDestination.TikTokCustomRtmp("rtmps://push.tiktokcdn.com/live", "stream-abcdef123456", null),
            )
        }
        assertThat(vm.uiState.value.savedTikTokDestination?.streamKey).isEqualTo("stream-abcdef123456")
    }
}
