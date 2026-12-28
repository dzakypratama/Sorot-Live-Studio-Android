package com.sorot.studio.feature.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.browser.customtabs.CustomTabsIntent
import com.sorot.studio.core.domain.model.PkceChallenge
import com.tiktok.open.sdk.auth.AuthApi
import com.tiktok.open.sdk.auth.AuthRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

data class TikTokOAuthCallbackPayload(
    val code: String?,
    val state: String?,
    val errorCode: String?,
    val grantedScopes: List<String>,
)

object TikTokAuthCallbackBus {
    private val _callbacks = MutableSharedFlow<TikTokOAuthCallbackPayload>(extraBufferCapacity = 4)
    val callbacks: SharedFlow<TikTokOAuthCallbackPayload> = _callbacks.asSharedFlow()

    fun emit(payload: TikTokOAuthCallbackPayload) {
        _callbacks.tryEmit(payload)
    }
}

@Singleton
class TikTokOAuthLauncher @Inject constructor(
    @Named("tiktok_client_key") private val buildClientKey: String,
    @Named("tiktok_redirect_uri") private val redirectUri: String,
) {
    private fun resolveClientKey(context: Context?): String {
        val saved = context
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString(KEY_CUSTOM_CLIENT_KEY, null)
            ?.trim()
            .orEmpty()
        return if (saved.isNotEmpty()) saved else buildClientKey.trim()
    }

    fun saveCustomClientKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_CLIENT_KEY, key.trim())
            .apply()
    }

    fun getEffectiveClientKey(context: Context?): String = resolveClientKey(context)

    fun hasValidClientKey(context: Context? = null): Boolean {
        val key = resolveClientKey(context)
        if (key.length < 8) return false
        val lower = key.lowercase()
        return !lower.contains("placeholder") &&
            !lower.startsWith("your_") &&
            !lower.contains("example") &&
            !lower.contains("changeme")
    }

    fun launch(activity: Activity, challenge: PkceChallenge) {
        val effectiveKey = resolveClientKey(activity)
        val scopeCsv = REQUESTED_SCOPES.joinToString(",")
        val launchedViaSdk = runCatching {
            val authApi = AuthApi(activity = activity)
            val request = AuthRequest(
                clientKey = effectiveKey,
                scope = scopeCsv,
                redirectUri = redirectUri,
                codeVerifier = challenge.codeVerifier,
                state = challenge.state,
            )
            authApi.authorize(
                request = request,
                authMethod = AuthApi.AuthMethod.TikTokApp,
            )
        }.getOrDefault(false)

        if (!launchedViaSdk) {
            launchViaChromeCustomTabs(activity, effectiveKey, scopeCsv, challenge)
        }
    }

    private fun launchViaChromeCustomTabs(
        context: Context,
        effectiveKey: String,
        scopeCsv: String,
        challenge: PkceChallenge,
    ) {
        val authUri = Uri.Builder()
            .scheme("https")
            .authority("www.tiktok.com")
            .path("/v2/auth/authorize/")
            .appendQueryParameter("client_key", effectiveKey)
            .appendQueryParameter("scope", scopeCsv)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("state", challenge.state)
            .appendQueryParameter("code_challenge", challenge.codeChallenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .build()

        val customTabs = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
        customTabs.launchUrl(context, authUri)
    }

    companion object {
        private const val PREFS_NAME = "sorot_tiktok_oauth_prefs"
        private const val KEY_CUSTOM_CLIENT_KEY = "custom_client_key"

        val REQUESTED_SCOPES = listOf(
            "user.info.basic",
            "user.info.profile",
            "user.info.stats",
        )
    }
}

class TikTokCallbackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        finish()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        intent?.let(::handleIntent)
        finish()
    }

    private fun handleIntent(intent: Intent) {
        val data = intent.data ?: return
        val code = data.getQueryParameter("code")
        val state = data.getQueryParameter("state")
        val error = data.getQueryParameter("error") ?: data.getQueryParameter("error_code")
        val scopes = data.getQueryParameter("scopes")
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

        TikTokAuthCallbackBus.emit(
            TikTokOAuthCallbackPayload(
                code = code,
                state = state,
                errorCode = error,
                grantedScopes = scopes,
            ),
        )
    }
}
