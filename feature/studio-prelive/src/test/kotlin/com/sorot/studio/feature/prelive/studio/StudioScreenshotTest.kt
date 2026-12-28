package com.sorot.studio.feature.prelive.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.designsystem.R as DesignR
import com.sorot.studio.core.domain.model.CanvasLayoutMode
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.model.PerformanceMetrics
import com.sorot.studio.core.domain.model.SourceType
import com.sorot.studio.core.domain.state.StudioWorkspaceController
import com.sorot.studio.feature.prelive.databinding.DialogStudioSettingsBinding
import com.sorot.studio.feature.prelive.databinding.ViewTiktokLiveStudioShellBinding
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Renders the flagship Sorot Live Studio XML workstation, phone portrait, and settings modal
 * under Robolectric for pixel-level visual inspection.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StudioScreenshotTest {

    private val sampleComments = listOf(
        LiveComment("1", "u1", "dina.p", "dina", "Halo kak, suaranya jernih banget!", 1L),
        LiveComment("2", "u2", "raka_gm", "raka", "Setup-nya keren banget, pakai kamera apa?", 2L, isModerator = true),
    )

    @Test
    @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    fun flagshipWorkstationXml() = captureShell("01_flagship_workstation", widthPx = 2560, heightPx = 1600, isLive = true) { c ->
        c.setLayoutMode(CanvasLayoutMode.LANDSCAPE)
        c.addSourceToActiveScene(SourceType.TEXT_OVERLAY, customName = "Lower Third", contentText = "MABAR RANK MYTHIC 60 FPS")
        c.addSourceToActiveScene(SourceType.LIVE_GOAL_WIDGET, customName = "Target LIVE")
        c.recordGiftForLeaderboard("Dina Pratama", "dina", 1450, giftCount = 42)
        val displayId = c.state.value.activeScene?.sources?.firstOrNull()?.id
        c.selectSource(displayId)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun flagshipPhonePortraitXml() = captureShell("02_flagship_phone_portrait", widthPx = 1233, heightPx = 2673, isLive = true) { c ->
        c.setLayoutMode(CanvasLayoutMode.PORTRAIT)
        c.addSourceToActiveScene(SourceType.TEXT_OVERLAY, customName = "Lower Third", contentText = "LIVE Q&A Spesial")
        c.addSourceToActiveScene(SourceType.LIVE_GOAL_WIDGET, customName = "Target LIVE")
        c.recordGiftForLeaderboard("Dina Pratama", "dina", 1450, giftCount = 38)
    }

    @Test
    @Config(qualifiers = "w800dp-h600dp-xhdpi")
    fun flagshipSettingsModalXml() {
        val themedContext = ContextThemeWrapper(RuntimeEnvironment.getApplication(), DesignR.style.Theme_SorotStudio_Base)
        val settingsBinding = DialogStudioSettingsBinding.inflate(LayoutInflater.from(themedContext))
        renderViewToPng(settingsBinding.root, "04_flagship_settings_modal", widthPx = 1120, heightPx = 1240)
    }

    private fun captureShell(
        name: String,
        widthPx: Int,
        heightPx: Int,
        isLive: Boolean = false,
        prepare: (StudioWorkspaceController) -> Unit = {},
    ) {
        val controller = StudioWorkspaceController()
        controller.updatePerformance(
            PerformanceMetrics(
                cpuUsagePercent = 14,
                memoryUsedMb = 312,
                bitrateKbps = 4500,
                fps = 60f,
                droppedFrames = 0,
            ),
        )
        controller.syncMicMeter(normalizedLevel = 0.76f, micMuted = false)
        prepare(controller)

        val themedContext = ContextThemeWrapper(
            RuntimeEnvironment.getApplication(),
            DesignR.style.Theme_SorotStudio_Base,
        )

        val binding = ViewTiktokLiveStudioShellBinding.inflate(LayoutInflater.from(themedContext))
        val shell = TikTokLiveStudioShellController(
            context = themedContext,
            binding = binding,
            controller = controller,
            onChatDraftChanged = {},
            onSendChat = {},
            onSwitchCamera = {},
            onToggleMic = {},
            onEditLiveInfo = ({}),
            onOpenStreamSettings = {},
            onOpenModeration = if (isLive) ({}) else null,
            onPrimaryLiveCta = {},
        )
        shell.attachCameraView(FrameLayout(themedContext).apply { setBackgroundColor(0xFF141B29.toInt()) })
        shell.render(
            workspace = controller.state.value,
            isLive = isLive,
            elapsedSeconds = if (isLive) 754L else 0L,
            title = "MABAR RANK MYTHIC 60 FPS",
            subtitle = "Gaming · Publik",
            thumbnailUri = null,
            creatorName = "Cikoo",
            isMicMuted = false,
            comments = if (isLive) sampleComments else emptyList(),
            chatDraft = "",
            statusMessage = null,
        )

        renderViewToPng(binding.root, name, widthPx, heightPx)
    }

    private fun renderViewToPng(root: View, name: String, widthPx: Int, heightPx: Int) {
        root.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, widthPx, heightPx)

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        val dir = File("build/studio-screenshots").apply { mkdirs() }
        val target = File(dir, "$name.png")
        FileOutputStream(target).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertThat(target.length()).isGreaterThan(5_000L)
    }
}
