package com.sorot.studio.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class SorotFormattersTest {

    @Test
    fun `formatDuration formats mm-ss and hh-mm-ss`() {
        assertThat(SorotFormatters.formatDuration(65)).isEqualTo("01:05")
        assertThat(SorotFormatters.formatDuration(3661)).isEqualTo("01:01:01")
    }

    @Test
    fun `formatBitrate formats kbps and Mbps`() {
        assertThat(SorotFormatters.formatBitrate(850)).isEqualTo("850 kbps")
        assertThat(SorotFormatters.formatBitrate(3500)).isEqualTo("3.5 Mbps")
    }

    @Test
    fun `maskSecret hides prefix while keeping last 4 chars`() {
        assertThat(SorotFormatters.maskSecret("stream-1234567890abcd")).endsWith("abcd")
        assertThat(SorotFormatters.maskSecret("stream-1234567890abcd")).doesNotContain("1234")
    }
}
