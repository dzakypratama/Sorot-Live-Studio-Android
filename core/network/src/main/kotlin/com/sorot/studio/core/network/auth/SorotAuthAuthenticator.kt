package com.sorot.studio.core.network.auth

import com.sorot.studio.core.database.vault.SecureCredentialStore
import com.sorot.studio.core.domain.model.AuthMode
import com.sorot.studio.core.network.api.SorotApiService
import com.sorot.studio.core.network.api.TikTokRefreshRequest
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

@Singleton
class AuthHeaderInterceptor @Inject constructor(
    private val credentialStore: SecureCredentialStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val session = credentialStore.loadSession()
        val request = if (session != null && session.accessToken.isNotBlank()) {
            chain.request().newBuilder()
                .header("Authorization", "Bearer ${session.accessToken}")
                .build()
        } else {
            chain.request()
        }
        return chain.proceed(request)
    }
}

@Singleton
class SorotAuthAuthenticator @Inject constructor(
    private val credentialStore: SecureCredentialStore,
    private val apiServiceProvider: Provider<SorotApiService>,
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        if (responseCount(response) >= 2) return null

        val current = credentialStore.loadSession() ?: return null
        if (current.authMode == AuthMode.DEBUG_DEMO || current.refreshToken.isBlank()) {
            return null
        }

        val refreshed = runBlocking {
            runCatching {
                apiServiceProvider.get().refreshTikTokToken(TikTokRefreshRequest(current.refreshToken))
            }.getOrNull()
        }

        val body = refreshed?.takeIf { it.isSuccessful }?.body() ?: run {
            credentialStore.clearSession()
            return null
        }

        val updated = current.copy(
            accessToken = body.accessToken,
            refreshToken = body.refreshToken,
            expiresAtEpochMs = System.currentTimeMillis() + body.expiresInSeconds * 1000L,
        )
        credentialStore.saveSession(updated)

        return response.request.newBuilder()
            .header("Authorization", "Bearer ${updated.accessToken}")
            .build()
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
