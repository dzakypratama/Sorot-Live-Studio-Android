package com.sorot.studio.core.database.vault

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import com.sorot.studio.core.domain.model.AuthMode
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.model.PkceChallenge
import com.sorot.studio.core.domain.model.StreamDestination
import com.sorot.studio.core.domain.model.TikTokUserProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

interface CryptoBox {
    fun encrypt(plaintext: String, associatedData: String): String
    fun decrypt(ciphertext: String, associatedData: String): String?
}

@Singleton
class TinkAndroidCryptoBox @Inject constructor(
    @ApplicationContext context: Context,
) : CryptoBox {

    private val aead: Aead by lazy {
        AeadConfig.register()
        val keysetHandle = AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NAME, KEYSET_PREF_FILE)
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
        keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    override fun encrypt(plaintext: String, associatedData: String): String {
        val encrypted = aead.encrypt(
            plaintext.toByteArray(Charsets.UTF_8),
            associatedData.toByteArray(Charsets.UTF_8),
        )
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    override fun decrypt(ciphertext: String, associatedData: String): String? = runCatching {
        val decoded = Base64.decode(ciphertext, Base64.NO_WRAP)
        val plain = aead.decrypt(decoded, associatedData.toByteArray(Charsets.UTF_8))
        String(plain, Charsets.UTF_8)
    }.getOrNull()

    companion object {
        private const val KEYSET_NAME = "sorot_vault_keyset"
        private const val KEYSET_PREF_FILE = "sorot_vault_keyset_prefs"
        private const val MASTER_KEY_URI = "android-keystore://sorot_studio_master_key"
    }
}

@Serializable
private data class StoredSessionDto(
    val openId: String,
    val displayName: String,
    val username: String,
    val avatarUrl: String?,
    val isVerified: Boolean,
    val followerCount: Long,
    val followingCount: Long,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMs: Long,
    val authMode: String,
)

@Serializable
private data class StoredDestinationDto(
    val serverUrl: String,
    val streamKey: String,
    val bridgeWssUrl: String?,
)

@Serializable
private data class StoredPkceDto(
    val codeVerifier: String,
    val codeChallenge: String,
    val state: String,
    val createdAtEpochMs: Long,
)

@Singleton
class SecureCredentialStore @Inject constructor(
    private val prefs: SharedPreferences,
    private val cryptoBox: CryptoBox,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun saveSession(session: AuthSession) {
        val dto = StoredSessionDto(
            openId = session.user.openId,
            displayName = session.user.displayName,
            username = session.user.username,
            avatarUrl = session.user.avatarUrl,
            isVerified = session.user.isVerified,
            followerCount = session.user.followerCount,
            followingCount = session.user.followingCount,
            accessToken = session.accessToken,
            refreshToken = session.refreshToken,
            expiresAtEpochMs = session.expiresAtEpochMs,
            authMode = session.authMode.name,
        )
        val encrypted = cryptoBox.encrypt(json.encodeToString(dto), AAD_SESSION)
        prefs.edit().putString(KEY_SESSION, encrypted).apply()
    }

    fun loadSession(): AuthSession? {
        val raw = prefs.getString(KEY_SESSION, null) ?: return null
        val decrypted = cryptoBox.decrypt(raw, AAD_SESSION) ?: return null
        return runCatching {
            val dto = json.decodeFromString<StoredSessionDto>(decrypted)
            AuthSession(
                user = TikTokUserProfile(
                    openId = dto.openId,
                    displayName = dto.displayName,
                    username = dto.username,
                    avatarUrl = dto.avatarUrl,
                    isVerified = dto.isVerified,
                    followerCount = dto.followerCount,
                    followingCount = dto.followingCount,
                ),
                accessToken = dto.accessToken,
                refreshToken = dto.refreshToken,
                expiresAtEpochMs = dto.expiresAtEpochMs,
                authMode = runCatching { AuthMode.valueOf(dto.authMode) }.getOrDefault(AuthMode.TIKTOK_OAUTH),
            )
        }.getOrNull()
    }

    fun clearSession() {
        prefs.edit().remove(KEY_SESSION).apply()
    }

    fun savePendingPkce(challenge: PkceChallenge) {
        val dto = StoredPkceDto(
            codeVerifier = challenge.codeVerifier,
            codeChallenge = challenge.codeChallenge,
            state = challenge.state,
            createdAtEpochMs = challenge.createdAtEpochMs,
        )
        val encrypted = cryptoBox.encrypt(json.encodeToString(dto), AAD_PKCE)
        prefs.edit().putString(KEY_PENDING_PKCE, encrypted).apply()
    }

    fun consumePendingPkce(): PkceChallenge? {
        val raw = prefs.getString(KEY_PENDING_PKCE, null) ?: return null
        prefs.edit().remove(KEY_PENDING_PKCE).apply()
        val decrypted = cryptoBox.decrypt(raw, AAD_PKCE) ?: return null
        return runCatching {
            val dto = json.decodeFromString<StoredPkceDto>(decrypted)
            PkceChallenge(
                codeVerifier = dto.codeVerifier,
                codeChallenge = dto.codeChallenge,
                state = dto.state,
                createdAtEpochMs = dto.createdAtEpochMs,
            )
        }.getOrNull()
    }

    fun saveTikTokDestination(ownerOpenId: String, destination: StreamDestination.TikTokCustomRtmp) {
        val dto = StoredDestinationDto(
            serverUrl = destination.serverUrl,
            streamKey = destination.streamKey,
            bridgeWssUrl = destination.bridgeWssUrl,
        )
        val key = destinationKey(ownerOpenId)
        val encrypted = cryptoBox.encrypt(json.encodeToString(dto), key)
        prefs.edit().putString(key, encrypted).apply()
    }

    fun loadTikTokDestination(ownerOpenId: String): StreamDestination.TikTokCustomRtmp? {
        val key = destinationKey(ownerOpenId)
        val raw = prefs.getString(key, null) ?: return null
        val decrypted = cryptoBox.decrypt(raw, key) ?: return null
        return runCatching {
            val dto = json.decodeFromString<StoredDestinationDto>(decrypted)
            StreamDestination.TikTokCustomRtmp(
                serverUrl = dto.serverUrl,
                streamKey = dto.streamKey,
                bridgeWssUrl = dto.bridgeWssUrl,
            )
        }.getOrNull()
    }

    fun clearDestinationForUser(ownerOpenId: String) {
        prefs.edit().remove(destinationKey(ownerOpenId)).apply()
    }

    private fun destinationKey(ownerOpenId: String): String = "dest_tiktok_$ownerOpenId"

    companion object {
        private const val KEY_SESSION = "vault_tiktok_session"
        private const val KEY_PENDING_PKCE = "vault_pending_pkce"
        private const val AAD_SESSION = "sorot_session_v1"
        private const val AAD_PKCE = "sorot_pkce_v1"
    }
}
