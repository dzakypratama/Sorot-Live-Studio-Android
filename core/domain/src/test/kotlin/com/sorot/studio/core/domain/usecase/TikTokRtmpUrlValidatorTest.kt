package com.sorot.studio.core.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.domain.error.AppError
import org.junit.jupiter.api.Test

class TikTokRtmpUrlValidatorTest {

    private val validator = ValidateTikTokRtmpCredentialsUseCase()

    @Test
    fun `accepts separate rtmps server URL and stream key with query token`() {
        val result = validator(
            rawServerUrl = "rtmps://push-rtmp-f5-tt01.tiktokcdn.com/game/",
            rawStreamKey = "stream-987654321?expire=1760000000&sign=abcdef",
            rawBridgeWssUrl = "wss://bridge.sorot.studio/live/123",
        )

        assertThat(result.isSuccess).isTrue()
        val dest = result.getOrNull()!!
        assertThat(dest.buildFullIngestUrl())
            .isEqualTo("rtmps://push-rtmp-f5-tt01.tiktokcdn.com/game/stream-987654321?expire=1760000000&sign=abcdef")
        assertThat(dest.toString()).doesNotContain("987654321")
    }

    @Test
    fun `splits combined rtmp URL pasted into server field`() {
        val result = validator(
            rawServerUrl = "rtmp://push.tiktokcdn.com/stage/stream-secretkey99",
            rawStreamKey = "",
        )

        assertThat(result.isSuccess).isTrue()
        val dest = result.getOrNull()!!
        assertThat(dest.serverUrl).isEqualTo("rtmp://push.tiktokcdn.com/stage")
        assertThat(dest.streamKey).isEqualTo("stream-secretkey99")
    }

    @Test
    fun `rejects non-rtmp scheme`() {
        val result = validator(
            rawServerUrl = "https://tiktok.com/live",
            rawStreamKey = "stream-123456",
        )

        assertThat(result).isInstanceOf(AppResult.Failure::class.java)
        assertThat(result.errorOrNull()).isInstanceOf(AppError.NetworkError.InvalidRtmpUrl::class.java)
    }

    @Test
    fun `rejects invalid bridge websocket URL`() {
        val result = validator(
            rawServerUrl = "rtmps://push.tiktokcdn.com/live",
            rawStreamKey = "stream-123456",
            rawBridgeWssUrl = "http://not-ws.example.com",
        )

        assertThat(result.isFailure).isTrue()
    }
}
