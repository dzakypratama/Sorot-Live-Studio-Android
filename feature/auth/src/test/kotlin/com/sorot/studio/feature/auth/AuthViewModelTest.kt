package com.sorot.studio.feature.auth

import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.common.TimeProvider
import com.sorot.studio.core.domain.model.AuthMode
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.model.TikTokUserProfile
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.BroadcastHistoryRepository
import com.sorot.studio.core.domain.repository.CredentialRepository
import com.sorot.studio.core.domain.repository.PreferencesRepository
import com.sorot.studio.core.domain.repository.UserPreferences
import com.sorot.studio.core.domain.usecase.DeleteAccountUseCase
import com.sorot.studio.core.domain.usecase.HandleTikTokAuthCallbackUseCase
import com.sorot.studio.core.domain.usecase.PkceGenerator
import com.sorot.studio.core.domain.usecase.SignInWithTikTokUseCase
import com.sorot.studio.core.domain.usecase.SignOutAndRevokeUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

class AuthViewModelTest {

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
    fun `blocks demo login until 18+ and community guidelines are checked`() = runTest {
        val sessionFlow = MutableStateFlow<AuthSession?>(null)
        val authRepo = mockk<AuthRepository>(relaxed = true)
        every { authRepo.sessionFlow } returns sessionFlow
        val prefsRepo = mockk<PreferencesRepository>(relaxed = true)
        every { prefsRepo.preferencesFlow } returns flowOf(UserPreferences())
        val credRepo = mockk<CredentialRepository>(relaxed = true)
        val histRepo = mockk<BroadcastHistoryRepository>(relaxed = true)
        val launcher = mockk<TikTokOAuthLauncher>(relaxed = true)
        val time = object : TimeProvider {
            override fun currentTimeMillis(): Long = 1000L
            override fun elapsedRealtimeMillis(): Long = 0L
        }

        val demoSession = AuthSession(
            user = TikTokUserProfile("demo-1", "Demo", "demo_user"),
            accessToken = "a",
            refreshToken = "r",
            expiresAtEpochMs = Long.MAX_VALUE,
            authMode = AuthMode.DEBUG_DEMO,
        )
        coEvery { authRepo.signInDemoAccount() } returns AppResult.Success(demoSession)

        val vm = AuthViewModel(
            authRepository = authRepo,
            preferencesRepository = prefsRepo,
            signInWithTikTokUseCase = SignInWithTikTokUseCase(PkceGenerator(time), authRepo),
            handleTikTokAuthCallbackUseCase = HandleTikTokAuthCallbackUseCase(authRepo),
            signOutAndRevokeUseCase = SignOutAndRevokeUseCase(authRepo),
            deleteAccountUseCase = DeleteAccountUseCase(authRepo, credRepo, histRepo),
            oAuthLauncher = launcher,
            redirectUri = "sorotstudio://auth/tiktok/callback",
            isDebugBuild = true,
        )
        advanceUntilIdle()

        // Attempt without accepting checkboxes
        vm.signInWithDemoAccount()
        advanceUntilIdle()
        assertThat(vm.uiState.value.errorMessage).contains("18+")
        coVerify(exactly = 0) { authRepo.signInDemoAccount() }

        // Accept both checkboxes and sign in
        vm.toggleAgeConfirmed(true)
        vm.toggleGuidelinesAccepted(true)
        vm.signInWithDemoAccount()
        advanceUntilIdle()

        coVerify(exactly = 1) { authRepo.signInDemoAccount() }
        assertThat(vm.uiState.value.errorMessage).isNull()
    }
}
