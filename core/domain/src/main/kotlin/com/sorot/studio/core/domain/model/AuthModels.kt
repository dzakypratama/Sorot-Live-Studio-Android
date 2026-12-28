package com.sorot.studio.core.domain.model

enum class AuthMode {
    TIKTOK_OAUTH,
    DEBUG_DEMO,
}

data class TikTokUserProfile(
    val openId: String,
    val displayName: String,
    val username: String,
    val avatarUrl: String? = null,
    val isVerified: Boolean = false,
    val followerCount: Long = 0L,
    val followingCount: Long = 0L,
) {
    val isEstimatedLiveEligible: Boolean
        get() = followerCount >= 1_000L
}

data class AuthSession(
    val user: TikTokUserProfile,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMs: Long,
    val authMode: AuthMode,
) {
    fun isExpired(nowEpochMs: Long, bufferMs: Long = 60_000L): Boolean =
        nowEpochMs + bufferMs >= expiresAtEpochMs

    override fun toString(): String =
        "AuthSession(openId=${user.openId}, username=@${user.username}, mode=$authMode, accessToken=***, refreshToken=***)"
}

data class PkceChallenge(
    val codeVerifier: String,
    val codeChallenge: String,
    val state: String,
    val createdAtEpochMs: Long,
) {
    override fun toString(): String = "PkceChallenge(state=${state.take(6)}..., codeVerifier=***)"
}
