package com.sorot.studio.core.domain.state

import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.domain.model.AudioChannelId
import com.sorot.studio.core.domain.model.CanvasLayoutMode
import com.sorot.studio.core.domain.model.SourceType
import com.sorot.studio.core.domain.model.StudioScene
import org.junit.jupiter.api.Test

class StudioWorkspaceControllerTest {

    @Test
    fun `enforces maximum 20 sources per scene`() {
        val controller = StudioWorkspaceController()
        controller.addScene("Adegan Uji")

        // Starts with 1 camera source, add 19 more -> total 20
        repeat(19) { idx ->
            val ok = controller.addSourceToActiveScene(SourceType.TEXT_OVERLAY, "Teks $idx")
            assertThat(ok).isTrue()
        }
        assertThat(controller.state.value.activeScene!!.sources).hasSize(StudioScene.MAX_SOURCES_PER_SCENE)

        // 21st source must be rejected
        val overflow = controller.addSourceToActiveScene(SourceType.IMAGE_LOGO, "Extra")
        assertThat(overflow).isFalse()
        assertThat(controller.state.value.activeScene!!.sources).hasSize(20)
    }

    @Test
    fun `mobile view is disabled in director mode and dual layout`() {
        val controller = StudioWorkspaceController()
        assertThat(controller.toggleMobileView()).isTrue()
        assertThat(controller.state.value.effectiveMobileView).isTrue()

        controller.setLayoutMode(CanvasLayoutMode.DUAL_LAYOUT)
        assertThat(controller.state.value.isMobileViewAllowed).isFalse()
        assertThat(controller.state.value.effectiveMobileView).isFalse()
        assertThat(controller.toggleMobileView()).isFalse()

        controller.setLayoutMode(CanvasLayoutMode.PORTRAIT)
        controller.setDirectorMode(true)
        assertThat(controller.state.value.isMobileViewAllowed).isFalse()
        assertThat(controller.toggleMobileView()).isFalse()
    }

    @Test
    fun `audio mixer, recording, and highlight clip updates state cleanly`() {
        val controller = StudioWorkspaceController()

        controller.setChannelVolume(AudioChannelId.MEDIA_BGM, 0.35f)
        controller.toggleChannelMute(AudioChannelId.SPEAKER_SYSTEM)
        val bgm = controller.state.value.audioChannels.first { it.id == AudioChannelId.MEDIA_BGM }
        val spk = controller.state.value.audioChannels.first { it.id == AudioChannelId.SPEAKER_SYSTEM }
        assertThat(bgm.volume).isWithin(0.01f).of(0.35f)
        assertThat(spk.muted).isTrue()

        controller.toggleRecording()
        controller.tickRecordingSecond()
        controller.captureHighlight(45L)
        assertThat(controller.state.value.recording.isRecording).isTrue()
        assertThat(controller.state.value.recording.recordedSeconds).isEqualTo(1L)
        assertThat(controller.state.value.recording.highlights).hasSize(1)
        assertThat(controller.state.value.recording.highlights.first().timestampSeconds).isEqualTo(45L)
    }

    @Test
    fun `magnetic center snap and clear display behave deterministically`() {
        val controller = StudioWorkspaceController()
        controller.addSourceToActiveScene(SourceType.BROWSER_SOURCE, "Alert Box")
        val srcId = controller.state.value.selectedSourceId!!

        // Move close to center (0.5f) triggers snapCenterXActive
        controller.moveSource(srcId, deltaX = 0.01f, deltaY = 0f)
        assertThat(controller.state.value.snapCenterXActive).isTrue()
        controller.clearSnapGuides()
        assertThat(controller.state.value.snapCenterXActive).isFalse()

        controller.toggleClearDisplay()
        assertThat(controller.state.value.clearDisplayEnabled).isTrue()
    }
}
