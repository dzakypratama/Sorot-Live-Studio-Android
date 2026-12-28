package com.sorot.studio.core.network.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST

@Serializable
data class TikTokExchangeRequest(
    val code: String,
    @SerialName("code_verifier") val codeVerifier: String,
    @SerialName("redirect_uri") val redirectUri: String,
)

@Serializable
data class TikTokRefreshRequest(
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
data class TikTokRevokeRequest(
    @SerialName("access_token") val accessToken: String,
)

@Serializable
data class TikTokProfileDto(
    @SerialName("open_id") val openId: String,
    @SerialName("display_name") val displayName: String,
    val username: String,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("is_verified") val isVerified: Boolean = false,
    @SerialName("follower_count") val followerCount: Long = 0L,
    @SerialName("following_count") val followingCount: Long = 0L,
)

@Serializable
data class AuthSessionResponse(
    val user: TikTokProfileDto,
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in_seconds") val expiresInSeconds: Long,
)

@Serializable
data class ModerationActionRequest(
    @SerialName("broadcast_id") val broadcastId: String,
    @SerialName("target_user_id") val targetUserId: String,
    val action: String,
)

@Serializable
data class UgcReportRequest(
    @SerialName("broadcast_id") val broadcastId: String,
    @SerialName("target_user_id") val targetUserId: String,
    @SerialName("comment_id") val commentId: String? = null,
    val reason: String,
    val notes: String,
)

interface SorotApiService {
    @POST("v1/auth/tiktok/exchange")
    suspend fun exchangeTikTokToken(@Body body: TikTokExchangeRequest): Response<AuthSessionResponse>

    @POST("v1/auth/tiktok/refresh")
    suspend fun refreshTikTokToken(@Body body: TikTokRefreshRequest): Response<AuthSessionResponse>

    @POST("v1/auth/tiktok/revoke")
    suspend fun revokeTikTokToken(@Body body: TikTokRevokeRequest): Response<Unit>

    @DELETE("v1/account")
    suspend fun deleteAccount(): Response<Unit>

    @POST("v1/moderation/action")
    suspend fun submitModerationAction(@Body body: ModerationActionRequest): Response<Unit>

    @POST("v1/ugc/report")
    suspend fun submitUgcReport(@Body body: UgcReportRequest): Response<Unit>
}
