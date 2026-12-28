package com.sorot.studio.core.network.auth

import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.common.TimeProvider
import com.sorot.studio.core.database.vault.SecureCredentialStore
import com.sorot.studio.core.domain.error.AppError
import com.sorot.studio.core.domain.model.AuthMode
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.model.PkceChallenge
import com.sorot.studio.core.domain.model.TikTokUserProfile
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.network.api.SorotApiService
import com.sorot.studio.core.network.api.TikTokExchangeRequest
import com.sorot.studio.core.network.api.TikTokRefreshRequest
import com.sorot.studio.core.network.api.TikTokRevokeRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TikTokAuthRepositoryImpl @Inject constructor(
    private val credentialStore: SecureCredentialStore,
    private val apiService: SorotApiService,
    private val timeProvider: TimeProvider,
) : AuthRepository {

    private val _sessionFlow = MutableStateFlow(credentialStore.loadSession())
    override val sessionFlow: Flow<AuthSession?> = _sessionFlow.asStateFlow()

    override suspend fun getCurrentSession(): AuthSession? = _sessionFlow.value

    override suspend fun savePendingPkce(challenge: PkceChallenge) {
        credentialStore.savePendingPkce(challenge)
    }

    override suspend fun consumePendingPkce(): PkceChallenge? =
        credentialStore.consumePendingPkce()

    override suspend fun exchangeAuthorizationCode(
        code: String,
        codeVerifier: String,
        redirectUri: String,
    ): AppResult<AuthSession, AppError.AuthError> {
        return runCatching {
            val response = apiService.exchangeTikTokToken(
                TikTokExchangeRequest(
                    code = code,
                    codeVerifier = codeVerifier,
                    redirectUri = redirectUri,
                ),
            )
            if (response.isSuccessful && response.body() != null) {
                val dto = response.body()!!
                val session = AuthSession(
                    user = TikTokUserProfile(
                        openId = dto.user.openId,
                        displayName = dto.user.displayName,
                        username = dto.user.username,
                        avatarUrl = dto.user.avatarUrl,
                        isVerified = dto.user.isVerified,
                        followerCount = dto.user.followerCount,
                        followingCount = dto.user.followingCount,
                    ),
                    accessToken = dto.accessToken,
                    refreshToken = dto.refreshToken,
                    expiresAtEpochMs = timeProvider.currentTimeMillis() + dto.expiresInSeconds * 1000L,
                    authMode = AuthMode.TIKTOK_OAUTH,
                )
                credentialStore.saveSession(session)
                _sessionFlow.value = session
                AppResult.Success(session)
            } else {
                AppResult.Failure(
                    AppError.AuthError.TokenExchangeFailed("HTTP ${response.code()}"),
                )
            }
        }.getOrElse { ex ->
            AppResult.Failure(
                AppError.AuthError.TokenExchangeFailed(ex.localizedMessage ?: "Jaringan tidak terjangkau"),
            )
        }
    }

    override suspend fun refreshSession(): AppResult<AuthSession, AppError.AuthError> {
        val current = _sessionFlow.value ?: return AppResult.Failure(AppError.AuthError.SessionExpired)
        if (current.authMode == AuthMode.DEBUG_DEMO) return AppResult.Success(current)

        return runCatching {
            val response = apiService.refreshTikTokToken(TikTokRefreshRequest(current.refreshToken))
            if (response.isSuccessful && response.body() != null) {
                val dto = response.body()!!
                val refreshed = current.copy(
                    accessToken = dto.accessToken,
                    refreshToken = dto.refreshToken,
                    expiresAtEpochMs = timeProvider.currentTimeMillis() + dto.expiresInSeconds * 1000L,
                )
                credentialStore.saveSession(refreshed)
                _sessionFlow.value = refreshed
                AppResult.Success(refreshed)
            } else {
                credentialStore.clearSession()
                _sessionFlow.value = null
                AppResult.Failure(AppError.AuthError.SessionExpired)
            }
        }.getOrElse {
            AppResult.Failure(AppError.AuthError.SessionExpired)
        }
    }

    override suspend fun signInDemoAccount(): AppResult<AuthSession, AppError.AuthError> {
        val demoSession = AuthSession(
            user = TikTokUserProfile(
                openId = "demo_tiktok_open_id_01",
                displayName = "Kreator Sorot (Demo)",
                username = "sorot_kreator",
                avatarUrl = null,
                isVerified = true,
                followerCount = 18_400L,
                followingCount = 245L,
            ),
            accessToken = "demo_access_token",
            refreshToken = "demo_refresh_token",
            expiresAtEpochMs = timeProvider.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000L,
            authMode = AuthMode.DEBUG_DEMO,
        )
        credentialStore.saveSession(demoSession)
        _sessionFlow.value = demoSession
        return AppResult.Success(demoSession)
    }

    override suspend fun signOutAndRevoke(): AppResult<Unit, AppError.AuthError> {
        val current = _sessionFlow.value
        if (current != null && current.authMode == AuthMode.TIKTOK_OAUTH) {
            runCatching { apiService.revokeTikTokToken(TikTokRevokeRequest(current.accessToken)) }
        }
        credentialStore.clearSession()
        _sessionFlow.value = null
        return AppResult.Success(Unit)
    }

    override suspend fun deleteAccount(): AppResult<Unit, AppError.AuthError> {
        val current = _sessionFlow.value
        if (current != null && current.authMode == AuthMode.TIKTOK_OAUTH) {
            runCatching { apiService.deleteAccount() }
        }
        credentialStore.clearSession()
        _sessionFlow.value = null
        return AppResult.Success(Unit)
    }
}
