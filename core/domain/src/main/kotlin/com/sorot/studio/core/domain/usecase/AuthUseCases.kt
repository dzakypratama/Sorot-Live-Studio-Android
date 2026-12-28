package com.sorot.studio.core.domain.usecase

import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.common.TimeProvider
import com.sorot.studio.core.domain.error.AppError
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.model.PkceChallenge
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.BroadcastHistoryRepository
import com.sorot.studio.core.domain.repository.CredentialRepository
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject

class PkceGenerator @Inject constructor(
    private val timeProvider: TimeProvider,
) {
    private val secureRandom = SecureRandom()

    fun generate(): PkceChallenge {
        val verifierBytes = ByteArray(48)
        secureRandom.nextBytes(verifierBytes)
        val codeVerifier = base64UrlEncode(verifierBytes)

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        val codeChallenge = base64UrlEncode(digest)

        val stateBytes = ByteArray(24)
        secureRandom.nextBytes(stateBytes)
        val state = base64UrlEncode(stateBytes)

        return PkceChallenge(
            codeVerifier = codeVerifier,
            codeChallenge = codeChallenge,
            state = state,
            createdAtEpochMs = timeProvider.currentTimeMillis(),
        )
    }

    private fun base64UrlEncode(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}

class SignInWithTikTokUseCase @Inject constructor(
    private val pkceGenerator: PkceGenerator,
    private val authRepository: AuthRepository,
) {
    suspend fun prepareOAuthChallenge(): PkceChallenge {
        val challenge = pkceGenerator.generate()
        authRepository.savePendingPkce(challenge)
        return challenge
    }

    suspend fun signInDemo(): AppResult<AuthSession, AppError.AuthError> =
        authRepository.signInDemoAccount()
}

class HandleTikTokAuthCallbackUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(
        code: String?,
        returnedState: String?,
        errorCode: String?,
        grantedScopes: List<String>,
        redirectUri: String,
    ): AppResult<AuthSession, AppError.AuthError> {
        val pending = authRepository.consumePendingPkce()

        if (!errorCode.isNullOrBlank()) {
            return if (errorCode.equals("access_denied", ignoreCase = true) ||
                errorCode.equals("user_canceled", ignoreCase = true)
            ) {
                AppResult.Failure(AppError.AuthError.TikTokLoginCancelled)
            } else {
                AppResult.Failure(AppError.AuthError.TokenExchangeFailed(errorCode))
            }
        }

        if (pending == null || returnedState.isNullOrBlank() || pending.state != returnedState) {
            return AppResult.Failure(AppError.AuthError.InvalidOAuthState)
        }

        if (code.isNullOrBlank()) {
            return AppResult.Failure(AppError.AuthError.TokenExchangeFailed("Authorization code kosong"))
        }

        val requiredScopes = listOf("user.info.basic")
        val missing = requiredScopes.filterNot { req -> grantedScopes.any { it.equals(req, ignoreCase = true) } }
        if (grantedScopes.isNotEmpty() && missing.isNotEmpty()) {
            return AppResult.Failure(AppError.AuthError.ScopeDenied(missing))
        }

        return authRepository.exchangeAuthorizationCode(
            code = code,
            codeVerifier = pending.codeVerifier,
            redirectUri = redirectUri,
        )
    }
}

class RefreshSessionUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(): AppResult<AuthSession, AppError.AuthError> =
        authRepository.refreshSession()
}

class SignOutAndRevokeUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(): AppResult<Unit, AppError.AuthError> =
        authRepository.signOutAndRevoke()
}

class DeleteAccountUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val credentialRepository: CredentialRepository,
    private val historyRepository: BroadcastHistoryRepository,
) {
    suspend operator fun invoke(): AppResult<Unit, AppError.AuthError> {
        val currentOpenId = authRepository.getCurrentSession()?.user?.openId
        val result = authRepository.deleteAccount()
        if (result is AppResult.Success && currentOpenId != null) {
            credentialRepository.clearCredentialsForUser(currentOpenId)
            historyRepository.deleteAllForUser(currentOpenId)
        }
        return result
    }
}
