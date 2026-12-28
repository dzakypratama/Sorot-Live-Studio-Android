package com.sorot.studio.core.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.common.TimeProvider
import com.sorot.studio.core.domain.error.AppError
import com.sorot.studio.core.domain.model.AuthMode
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.model.PkceChallenge
import com.sorot.studio.core.domain.model.TikTokUserProfile
import com.sorot.studio.core.domain.repository.AuthRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class PkceAndTikTokAuthTest {

    private val fixedTime = object : TimeProvider {
        override fun currentTimeMillis(): Long = 1_700_000_000_000L
        override fun elapsedRealtimeMillis(): Long = 10_000L
    }

    @Test
    fun `pkce generator creates RFC 7636 compliant base64url verifier and challenge`() {
        val generator = PkceGenerator(fixedTime)
        val challenge = generator.generate()

        assertThat(challenge.codeVerifier.length).isAtLeast(43)
        assertThat(challenge.codeChallenge.length).isAtLeast(43)
        assertThat(challenge.codeVerifier).doesNotContain("=")
        assertThat(challenge.codeChallenge).doesNotContain("=")
        assertThat(challenge.codeVerifier).isNotEqualTo(challenge.codeChallenge)
        assertThat(challenge.toString()).doesNotContain(challenge.codeVerifier)
    }

    @Test
    fun `callback rejects mismatched OAuth state`() = runTest {
        val authRepo = mockk<AuthRepository>()
        coEvery { authRepo.consumePendingPkce() } returns PkceChallenge(
            codeVerifier = "verifier123",
            codeChallenge = "challenge123",
            state = "expected-state",
            createdAtEpochMs = 1L,
        )

        val useCase = HandleTikTokAuthCallbackUseCase(authRepo)
        val result = useCase(
            code = "auth-code",
            returnedState = "tampered-state",
            errorCode = null,
            grantedScopes = listOf("user.info.basic"),
            redirectUri = "sorotstudio://auth/tiktok/callback",
        )

        assertThat(result).isEqualTo(AppResult.Failure(AppError.AuthError.InvalidOAuthState))
        coVerify(exactly = 0) { authRepo.exchangeAuthorizationCode(any(), any(), any()) }
    }

    @Test
    fun `callback handles cancellation cleanly`() = runTest {
        val authRepo = mockk<AuthRepository>()
        coEvery { authRepo.consumePendingPkce() } returns null

        val useCase = HandleTikTokAuthCallbackUseCase(authRepo)
        val result = useCase(
            code = null,
            returnedState = null,
            errorCode = "access_denied",
            grantedScopes = emptyList(),
            redirectUri = "sorotstudio://auth/tiktok/callback",
        )

        assertThat(result).isEqualTo(AppResult.Failure(AppError.AuthError.TikTokLoginCancelled))
    }

    @Test
    fun `callback exchanges valid code with stored PKCE verifier`() = runTest {
        val authRepo = mockk<AuthRepository>()
        val expectedSession = AuthSession(
            user = TikTokUserProfile(
                openId = "tt-open-1",
                displayName = "Kreator Sorot",
                username = "kreator_sorot",
                followerCount = 12_400,
            ),
            accessToken = "acc-token",
            refreshToken = "ref-token",
            expiresAtEpochMs = 1_900_000_000_000L,
            authMode = AuthMode.TIKTOK_OAUTH,
        )
        coEvery { authRepo.consumePendingPkce() } returns PkceChallenge(
            codeVerifier = "valid-verifier",
            codeChallenge = "valid-challenge",
            state = "good-state",
            createdAtEpochMs = 1L,
        )
        coEvery {
            authRepo.exchangeAuthorizationCode("good-code", "valid-verifier", "sorotstudio://auth/tiktok/callback")
        } returns AppResult.Success(expectedSession)

        val useCase = HandleTikTokAuthCallbackUseCase(authRepo)
        val result = useCase(
            code = "good-code",
            returnedState = "good-state",
            errorCode = null,
            grantedScopes = listOf("user.info.basic", "user.info.profile"),
            redirectUri = "sorotstudio://auth/tiktok/callback",
        )

        assertThat(result).isEqualTo(AppResult.Success(expectedSession))
        assertThat(expectedSession.toString()).doesNotContain("acc-token")
    }
}
