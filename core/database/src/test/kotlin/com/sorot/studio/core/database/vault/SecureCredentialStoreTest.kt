package com.sorot.studio.core.database.vault

import android.content.Context
import android.util.Base64
import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.domain.model.AuthMode
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.model.StreamDestination
import com.sorot.studio.core.domain.model.TikTokUserProfile
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SecureCredentialStoreTest {

    private class DeterministicTestCryptoBox : CryptoBox {
        override fun encrypt(plaintext: String, associatedData: String): String {
            val payload = "$associatedData::$plaintext"
            return Base64.encodeToString(payload.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }

        override fun decrypt(ciphertext: String, associatedData: String): String? {
            val decoded = String(Base64.decode(ciphertext, Base64.NO_WRAP), Charsets.UTF_8)
            val prefix = "$associatedData::"
            return if (decoded.startsWith(prefix)) decoded.removePrefix(prefix) else null
        }
    }

    @Test
    fun `encrypts and isolates TikTok stream key per openId`() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("test_vault", Context.MODE_PRIVATE)
        val store = SecureCredentialStore(prefs, DeterministicTestCryptoBox())

        val destA = StreamDestination.TikTokCustomRtmp(
            serverUrl = "rtmps://push.tiktokcdn.com/game",
            streamKey = "stream-userA-secret",
        )
        val destB = StreamDestination.TikTokCustomRtmp(
            serverUrl = "rtmps://push.tiktokcdn.com/game",
            streamKey = "stream-userB-secret",
        )

        store.saveTikTokDestination("open_A", destA)
        store.saveTikTokDestination("open_B", destB)

        // Raw stored preference must not contain plaintext stream key
        val rawValue = prefs.getString("dest_tiktok_open_A", "")!!
        assertThat(rawValue).doesNotContain("stream-userA-secret")

        assertThat(store.loadTikTokDestination("open_A")).isEqualTo(destA)
        assertThat(store.loadTikTokDestination("open_B")).isEqualTo(destB)

        store.clearDestinationForUser("open_A")
        assertThat(store.loadTikTokDestination("open_A")).isNull()
        assertThat(store.loadTikTokDestination("open_B")).isEqualTo(destB)
    }

    @Test
    fun `round trips encrypted TikTok auth session`() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("test_vault_session", Context.MODE_PRIVATE)
        val store = SecureCredentialStore(prefs, DeterministicTestCryptoBox())

        val session = AuthSession(
            user = TikTokUserProfile(
                openId = "tt-open-77",
                displayName = "Rina Studio",
                username = "rinastudio",
                followerCount = 5400L,
            ),
            accessToken = "super-secret-access",
            refreshToken = "super-secret-refresh",
            expiresAtEpochMs = 2_000_000_000_000L,
            authMode = AuthMode.TIKTOK_OAUTH,
        )

        store.saveSession(session)
        assertThat(store.loadSession()).isEqualTo(session)

        store.clearSession()
        assertThat(store.loadSession()).isNull()
    }
}
