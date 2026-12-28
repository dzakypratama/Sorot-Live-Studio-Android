package com.sorot.studio.feature.broadcast

import android.content.Context
import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.common.TimeProvider
import com.sorot.studio.core.domain.model.BroadcastConfig
import com.sorot.studio.core.domain.model.InteractionMode
import com.sorot.studio.core.domain.model.StreamDestination
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.BroadcastHistoryRepository
import com.sorot.studio.core.domain.state.ActiveBroadcastConfigHolder
import com.sorot.studio.core.domain.state.BroadcastState
import com.sorot.studio.core.domain.state.StudioWorkspaceController
import com.sorot.studio.core.domain.usecase.BuildLocalSummaryUseCase
import com.sorot.studio.core.domain.usecase.CalculateHourlyDataUsageUseCase
import com.sorot.studio.core.domain.usecase.EndBroadcastUseCase
import com.sorot.studio.core.domain.usecase.FilterCommentUseCase
import com.sorot.studio.core.media.FakeLiveStreamEngine
import com.sorot.studio.core.media.ProcessStatsSampler
import com.sorot.studio.core.network.interaction.InteractionSourceFactory
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test

class BroadcastViewModelTest {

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
    fun `simulator session transitions to Live and saves local summary when ended`() = runTest(testDispatcher) {
        val context = mockk<Context>(relaxed = true)
        val authRepo = mockk<AuthRepository>()
        val historyRepo = mockk<BroadcastHistoryRepository>(relaxed = true)
        coEvery { authRepo.getCurrentSession() } returns null

        val holder = ActiveBroadcastConfigHolder().apply {
            update(
                BroadcastConfig(
                    title = "Uji Siaran",
                    category = "Gaming",
                    destination = StreamDestination.LocalSimulator,
                    interactionMode = InteractionMode.LOCAL_SIMULATOR,
                ),
            )
        }
        val fixedTime = object : TimeProvider {
            private var now = 1_700_000_000_000L
            override fun currentTimeMillis(): Long = now.also { now += 5_000L }
            override fun elapsedRealtimeMillis(): Long = 0L
        }

        val vm = BroadcastViewModel(
            appContext = context,
            streamEngine = FakeLiveStreamEngine(),
            workspaceController = StudioWorkspaceController(),
            configHolder = holder,
            interactionSourceFactory = InteractionSourceFactory(OkHttpClient(), FilterCommentUseCase()),
            authRepository = authRepo,
            historyRepository = historyRepo,
            endBroadcastUseCase = EndBroadcastUseCase(BuildLocalSummaryUseCase(), historyRepo),
            calculateHourlyDataUsageUseCase = CalculateHourlyDataUsageUseCase(),
            processStatsSampler = ProcessStatsSampler(),
            timeProvider = fixedTime,
        )

        vm.startSessionIfNeeded()
        runCurrent()
        assertThat(vm.uiState.value.broadcastState).isInstanceOf(BroadcastState.Live::class.java)

        vm.finishBroadcastNow()
        runCurrent()

        assertThat(vm.uiState.value.endedSummaryId).isNotNull()
        coVerify { historyRepo.saveSummary(any()) }
    }
}
