package com.sorot.studio.feature.analytics

import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.domain.model.AuthMode
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.model.BroadcastSummary
import com.sorot.studio.core.domain.model.TikTokUserProfile
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.BroadcastHistoryRepository
import io.mockk.coEvery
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

class AnalyticsViewModelTest {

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
    fun `loads local Room summary when requested by summaryId`() = runTest {
        val summary = BroadcastSummary(
            id = "sum-1",
            ownerOpenId = "open-1",
            title = "Live Musik Akustik",
            category = "Musik",
            destinationLabel = "TikTok LIVE",
            startedAtEpochMs = 1000L,
            endedAtEpochMs = 361000L,
            durationSeconds = 360L,
            uniqueViewers = 240,
            peakViewers = 95,
            newFollowers = 18,
            totalGiftCoins = 420,
            totalComments = 134,
            averageBitrateKbps = 2800,
            averageFps = 29.7f,
        )
        val authRepo = mockk<AuthRepository>()
        val histRepo = mockk<BroadcastHistoryRepository>(relaxed = true)
        every { authRepo.sessionFlow } returns flowOf(
            AuthSession(
                user = TikTokUserProfile("open-1", "Musisi", "musisi"),
                accessToken = "a",
                refreshToken = "r",
                expiresAtEpochMs = Long.MAX_VALUE,
                authMode = AuthMode.TIKTOK_OAUTH,
            ),
        )
        every { histRepo.observeHistory("open-1") } returns flowOf(listOf(summary))
        coEvery { histRepo.getSummaryById("sum-1") } returns summary

        val vm = AnalyticsViewModel(authRepo, histRepo)
        vm.loadSummary("sum-1")
        advanceUntilIdle()

        assertThat(vm.uiState.value.history).hasSize(1)
        assertThat(vm.uiState.value.selectedSummary).isEqualTo(summary)
    }
}
