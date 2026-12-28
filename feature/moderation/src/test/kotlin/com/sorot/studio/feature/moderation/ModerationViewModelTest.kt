package com.sorot.studio.feature.moderation

import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.domain.error.AppError
import com.sorot.studio.core.domain.model.ModerationAction
import com.sorot.studio.core.domain.model.ModerationRule
import com.sorot.studio.core.domain.model.ViewerMember
import com.sorot.studio.core.domain.repository.ModerationRepository
import com.sorot.studio.core.domain.usecase.ModerateViewerUseCase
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

class ModerationViewModelTest {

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
    fun `rolls back optimistic viewer block when moderation call fails`() = runTest {
        val repo = mockk<ModerationRepository>(relaxed = true)
        every { repo.observeModerationRule() } returns flowOf(ModerationRule())
        val viewer = ViewerMember("u1", "Alex", "alex")
        coEvery { repo.applyViewerAction("b1", viewer, ModerationAction.BLOCK) } returns
            AppResult.Failure(AppError.NetworkError.ApiTimeout)

        val vm = ModerationViewModel(repo, ModerateViewerUseCase(repo))
        vm.syncViewers(listOf(viewer))
        vm.applyViewerAction("b1", viewer, ModerationAction.BLOCK)
        advanceUntilIdle()

        assertThat(vm.uiState.value.viewers.first().isBlocked).isFalse()
        assertThat(vm.uiState.value.feedbackMessage).contains("batas waktu")
    }
}
