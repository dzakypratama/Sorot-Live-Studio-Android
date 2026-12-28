package com.sorot.studio.feature.prelive.studio

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.core.designsystem.R as DesignR
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.domain.model.AudioChannelId
import com.sorot.studio.core.domain.model.AudioChannelState
import com.sorot.studio.core.domain.model.CanvasLayoutMode
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.model.SceneSource
import com.sorot.studio.core.domain.model.SceneTransitionType
import com.sorot.studio.core.domain.model.SourceType
import com.sorot.studio.core.domain.model.StudioScene
import com.sorot.studio.core.domain.model.StudioWorkspaceState
import com.sorot.studio.core.domain.state.StudioWorkspaceController
import com.sorot.studio.feature.prelive.databinding.DialogAddSourceBinding
import com.sorot.studio.feature.prelive.databinding.DialogStudioSettingsBinding
import com.sorot.studio.feature.prelive.databinding.ItemAddSourceOptionBinding
import com.sorot.studio.feature.prelive.databinding.ItemAudioChannelBinding
import com.sorot.studio.feature.prelive.databinding.ItemLiveChatBinding
import com.sorot.studio.feature.prelive.databinding.ItemScenePillBinding
import com.sorot.studio.feature.prelive.databinding.ItemStudioSourceBinding
import com.sorot.studio.feature.prelive.databinding.ViewTiktokLiveStudioShellBinding
import java.util.Locale

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

private data class AddSourceCatalogEntry(
    val displayTitle: String,
    val description: String,
    val sourceType: SourceType,
)

private val AddSourceCatalog = listOf(
    AddSourceCatalogEntry("Mikrofon Eksternal", "Tangkap suara mikrofon USB-C, clip-on, atau headset Bluetooth Android.", SourceType.BROWSER_SOURCE),
    AddSourceCatalogEntry("Audio Internal Android", "Tangkap suara game dan aplikasi internal Android secara real-time.", SourceType.BROWSER_SOURCE),
    AddSourceCatalogEntry("Overlay Browser", "Tambahkan alert Saweria, Tako, SociaBuzz, atau widget web interaktif.", SourceType.BROWSER_SOURCE),
    AddSourceCatalogEntry("Blok Warna", "Latar belakang warna solid atau aksen bingkai untuk komposisi studio.", SourceType.FRAME_EFFECT),
    AddSourceCatalogEntry("Tangkap Layar HP", "Tangkap layar Android penuh secara zero-copy GPU 60 FPS.", SourceType.SCREEN_CAPTURE),
    AddSourceCatalogEntry("Gambar / Logo PNG", "Tampilkan watermark channel, bingkai facecam, atau banner promo.", SourceType.IMAGE_LOGO),
    AddSourceCatalogEntry("Slideshow Sponsor", "Putar galeri gambar sponsor secara otomatis bergantian.", SourceType.IMAGE_LOGO),
    AddSourceCatalogEntry("Kamera HP Kedua (Wi-Fi)", "Hubungkan kamera ponsel lain melalui jaringan Wi-Fi lokal.", SourceType.CAMERA),
    AddSourceCatalogEntry("Media Video", "Putar intro siaran, animasi loop, atau transisi video MP4.", SourceType.GAME_CAPTURE),
    AddSourceCatalogEntry("Song Request", "Widget permintaan lagu penonton secara otomatis di layar.", SourceType.LIVE_GOAL_WIDGET),
    AddSourceCatalogEntry("Nested Scene", "Sisipkan adegan lain sebagai lapisan komposisi di adegan aktif.", SourceType.FRAME_EFFECT),
    AddSourceCatalogEntry("Teks & Lower-Third", "Tambahkan judul siaran, ticker info, atau running text profesional.", SourceType.TEXT_OVERLAY),
    AddSourceCatalogEntry("Jam & Timer LIVE", "Tampilkan jam real-time atau hitung mundur sesi siaran.", SourceType.TEXT_OVERLAY),
    AddSourceCatalogEntry("Kamera USB (UVC)", "Hubungkan kamera eksternal USB-C / capture card HDMI ke Android.", SourceType.CAMERA),
    AddSourceCatalogEntry("Tangkap Game / Aplikasi", "Tangkap jendela game atau aplikasi Android tertentu secara optimal.", SourceType.GAME_CAPTURE),
)

/**
 * Pure Android XML/ViewBinding controller faithfully recreating the Cikoo Live Studio UI:
 * - Far-left vertical icon rail (Sources / Audio / Lagu / Chat / Studio / Settings)
 * - Contextual left inspector + center canvas with crimson-red 8-square-handle selection + floating toolbar + zoom pill
 * - Right persistent Audio panel with cyan/teal sliders
 * - Bottom solid-white active Scene switcher pills + Fade / Rekam / Crimson Start Streaming CTA
 * - 2-Column Add Source modal & HP Kentang / Theme switcher Settings modal
 */
class TikTokLiveStudioShellController(
    private val context: Context,
    private val binding: ViewTiktokLiveStudioShellBinding,
    private val controller: StudioWorkspaceController,
    private val onChatDraftChanged: (String) -> Unit,
    private val onSendChat: () -> Unit,
    private val onSwitchCamera: () -> Unit,
    private val onToggleMic: () -> Unit,
    private val onEditLiveInfo: (() -> Unit)?,
    private val onOpenStreamSettings: () -> Unit,
    private val onOpenModeration: (() -> Unit)?,
    private val onPrimaryLiveCta: () -> Unit,
) {
    private val scenePillsAdapter: ScenePillsAdapter
    private val sourcesAdapter: SourcesAdapter
    private val audioAdapter: AudioAdapter
    private val chatAdapter: ChatAdapter

    private val isWorkstationMode: Boolean = binding.panelAudio.parent != binding.panelSources.parent
    private var activeRailIndex = 0 // 0=Sources, 1=Audio(portrait), 2=Lagu, 3=Chat, 4=Studio
    private var latestWorkspace: StudioWorkspaceState = controller.state.value
    private var suppressDraftWatcher = false

    // Local Settings state matching step_29
    private var modeHpKentang = false
    private var perfPreset = 1 // 0=Hemat, 1=Seimbang, 2=Kualitas
    private var threadPriority = 1 // 0=Normal, 1=Tinggi, 2=Sangat tinggi
    private var themeMode = 0 // 0=Hitam, 1=Abu, 2=Hitam pekat

    init {
        binding.interactiveCanvas.callbacks = object : InteractiveStudioCanvasView.Callbacks {
            override fun onSelectSource(sourceId: String?) = controller.selectSource(sourceId)
            override fun onMoveSource(sourceId: String, deltaX: Float, deltaY: Float) =
                controller.moveSource(sourceId, deltaX, deltaY)
            override fun onResizeSource(sourceId: String, newScale: Float) =
                controller.resizeSource(sourceId, newScale)
            override fun onDragFinished() = controller.clearSnapGuides()
        }

        // Top Bar Controls
        binding.btnSwitchCamera.setOnClickListener { onSwitchCamera() }
        binding.btnEditLiveInfo.isVisible = onEditLiveInfo != null
        binding.btnEditLiveInfo.setOnClickListener { onEditLiveInfo?.invoke() }
        binding.btnTopModeration.isVisible = onOpenModeration != null
        binding.btnTopModeration.setOnClickListener { onOpenModeration?.invoke() }

        // Far-Left Vertical Icon Rail
        binding.railSources.setOnClickListener { selectRail(0) }
        binding.railAudio.setOnClickListener { selectRail(1) }
        binding.railLagu.setOnClickListener { selectRail(2) }
        binding.railChat.setOnClickListener { selectRail(3) }
        binding.railStudio.setOnClickListener { selectRail(4) }
        binding.railSettings.setOnClickListener { showStudioSettingsModal() }

        // Floating Source Action Toolbar (step_17)
        binding.btnFloatProperties.setOnClickListener { showSourcePropertiesDialog() }
        binding.btnFloatFilters.setOnClickListener { showColorCorrectionDialog() }
        binding.btnFloatCrop.setOnClickListener {
            latestWorkspace.selectedSourceId?.let { id ->
                val cur = latestWorkspace.activeScene?.sources?.firstOrNull { it.id == id }?.scale ?: 1f
                controller.resizeSource(id, (cur * 0.9f).coerceAtLeast(0.45f))
            }
        }
        binding.btnFloatTransform.setOnClickListener {
            latestWorkspace.selectedSourceId?.let { id ->
                controller.moveSource(id, 0f, 0f)
                controller.resizeSource(id, 1.0f)
            }
        }
        binding.btnFloatDelete.setOnClickListener {
            latestWorkspace.selectedSourceId?.let(controller::removeSource)
        }

        // Floating Canvas Zoom Pill (step_27)
        binding.btnZoomOut.setOnClickListener { adjustZoom(-8) }
        binding.btnZoomIn.setOnClickListener { adjustZoom(+8) }
        binding.btnZoomReset.setOnClickListener {
            binding.interactiveCanvas.canvasZoomPercent = 92
            binding.tvZoomPercent.text = "92%"
        }

        // Sources Inspector
        sourcesAdapter = SourcesAdapter(
            onSelect = controller::selectSource,
            onToggleVisible = controller::toggleSourceVisibility,
            onToggleLock = controller::toggleSourceLock,
        )
        binding.rvSources.layoutManager = LinearLayoutManager(context)
        binding.rvSources.adapter = sourcesAdapter
        binding.btnAddSource.setOnClickListener { showAddSourceModal() }
        binding.btnRemoveSelectedSource.setOnClickListener {
            latestWorkspace.selectedSourceId?.let(controller::removeSource)
        }

        // Audio Mixer (Cyan Sliders)
        audioAdapter = AudioAdapter(
            onVolumeChanged = controller::setChannelVolume,
            onMuteToggle = { channelId ->
                if (channelId == AudioChannelId.MIC) onToggleMic() else controller.toggleChannelMute(channelId)
            },
        )
        binding.rvAudioMixer.layoutManager = LinearLayoutManager(context)
        binding.rvAudioMixer.adapter = audioAdapter
        binding.btnToggleNoiseSuppression.setOnClickListener { controller.toggleMicNoiseSuppression() }

        // Lagu / Soundboard
        binding.btnOpenSfxPads.setOnClickListener { showSfxDialog() }

        // Chat
        chatAdapter = ChatAdapter()
        binding.rvChat.layoutManager = LinearLayoutManager(context)
        binding.rvChat.adapter = chatAdapter
        binding.etChatDraft.doAfterTextChanged { text ->
            if (!suppressDraftWatcher) onChatDraftChanged(text?.toString().orEmpty())
        }
        binding.btnSendChat.setOnClickListener { onSendChat() }

        // Studio Layout Controls
        binding.btnLayoutLandscape.setOnClickListener { controller.setLayoutMode(CanvasLayoutMode.LANDSCAPE) }
        binding.btnLayoutPortrait.setOnClickListener { controller.setLayoutMode(CanvasLayoutMode.PORTRAIT) }
        binding.btnLayoutDual.setOnClickListener { controller.setLayoutMode(CanvasLayoutMode.DUAL_LAYOUT) }
        binding.btnToggleMobileView.setOnClickListener { controller.toggleMobileView() }

        // Bottom Scene Switcher Pills (Active = Solid White Pill!)
        scenePillsAdapter = ScenePillsAdapter(onSelect = controller::selectScene)
        binding.rvScenePills.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        binding.rvScenePills.adapter = scenePillsAdapter
        binding.btnAddScenePill.setOnClickListener { controller.addScene() }

        // Bottom-Right Iconic Pills: Fade / Rekam / Start Streaming
        binding.btnCycleTransition.setOnClickListener {
            val current = latestWorkspace.activeScene?.transition ?: SceneTransitionType.FADE
            val next = when (current) {
                SceneTransitionType.FADE -> SceneTransitionType.SLIDE
                SceneTransitionType.SLIDE -> SceneTransitionType.CUT
                SceneTransitionType.CUT -> SceneTransitionType.FADE
            }
            controller.updateSceneTransition(next)
        }
        binding.btnRecordPill.setOnClickListener { controller.toggleRecording() }
        binding.btnPrimaryLiveCta.setOnClickListener { onPrimaryLiveCta() }

        updateRailVisibility()
    }

    fun attachCameraView(cameraView: View) {
        binding.interactiveCanvas.setCameraPreviewView(cameraView)
    }

    fun render(
        workspace: StudioWorkspaceState,
        isLive: Boolean,
        elapsedSeconds: Long,
        title: String,
        subtitle: String,
        thumbnailUri: String?,
        creatorName: String?,
        isMicMuted: Boolean,
        comments: List<LiveComment>,
        chatDraft: String,
        statusMessage: String?,
    ) {
        latestWorkspace = workspace

        // Top Header Readouts
        binding.tvLiveBadge.isVisible = isLive
        if (isLive) {
            binding.tvLiveBadge.text = "LIVE · ${SorotFormatters.formatDuration(elapsedSeconds)}"
        }
        val p = workspace.performance
        binding.tvTopTelemetry.text = if (isWorkstationMode) {
            "${String.format(Locale.US, "%.0f", p.fps.coerceAtLeast(30f))} FPS · CPU ${p.cpuUsagePercent}%"
        } else {
            "${String.format(Locale.US, "%.0f", p.fps.coerceAtLeast(30f))} FPS · ${p.cpuUsagePercent}%"
        }

        val banner = workspace.noticeBanner ?: statusMessage
        binding.tvStatusBanner.isVisible = !banner.isNullOrBlank()
        binding.tvStatusBanner.text = banner.orEmpty()

        // Canvas + Floating Source Bar
        val hostName = creatorName?.takeIf { it.isNotBlank() } ?: "Kreator"
        binding.interactiveCanvas.render(workspace, comments, hostName, isLive = isLive)
        binding.floatingSourceBar.isVisible = workspace.selectedSourceId != null

        // Layout Mode Pills
        styleModePill(binding.btnLayoutLandscape, workspace.layoutMode == CanvasLayoutMode.LANDSCAPE)
        styleModePill(binding.btnLayoutPortrait, workspace.layoutMode == CanvasLayoutMode.PORTRAIT)
        styleModePill(binding.btnLayoutDual, workspace.layoutMode == CanvasLayoutMode.DUAL_LAYOUT)
        binding.btnToggleMobileView.setBackgroundResource(
            if (workspace.effectiveMobileView) DesignR.drawable.bg_row_crimson_solid else DesignR.drawable.bg_scene_pill_inactive,
        )
        binding.btnToggleMobileView.setTextColor(
            if (workspace.effectiveMobileView) 0xFFFFFFFF.toInt() else 0xFF94A3B8.toInt(),
        )

        // Sources
        val activeSources = workspace.activeScene?.sources?.sortedByDescending { it.zIndex }.orEmpty()
        binding.tvSourcesHeader.text = "Sources (${activeSources.size})"
        sourcesAdapter.submit(activeSources, workspace.selectedSourceId)

        // Audio Mixer
        val micNoiseOn = workspace.audioChannels.firstOrNull { it.id == AudioChannelId.MIC }?.noiseSuppression ?: true
        binding.btnToggleNoiseSuppression.text = if (micNoiseOn) "NR ON" else "NR OFF"
        binding.btnToggleNoiseSuppression.setBackgroundResource(
            if (micNoiseOn) DesignR.drawable.bg_pill_good else DesignR.drawable.bg_scene_pill_inactive,
        )
        audioAdapter.submit(workspace.audioChannels)

        // Chat
        binding.tvEmptyChat.isVisible = comments.isEmpty()
        binding.rvChat.isVisible = comments.isNotEmpty()
        binding.chatInputBar.isVisible = isLive
        chatAdapter.submit(comments)
        if (binding.etChatDraft.text.toString() != chatDraft) {
            suppressDraftWatcher = true
            binding.etChatDraft.setText(chatDraft)
            binding.etChatDraft.setSelection(chatDraft.length)
            suppressDraftWatcher = false
        }

        // Target LIVE & Top Gifters
        val goal = workspace.monetizationGoal
        binding.tvGoalSummary.text = "${goal.title} · ${goal.currentCount}/${goal.targetCount} ${goal.giftName}"
        binding.pbGoalProgress.progress = (goal.progress * 100f).toInt().coerceIn(0, 100)
        binding.tvTopGifters.text = if (workspace.gifterRankings.isEmpty()) {
            "Belum ada gift masuk."
        } else {
            workspace.gifterRankings.joinToString("\n") { "#${it.rank} ${it.displayName} · ${it.coins} koin" }
        }

        // Bottom Scene Pills (Active = Solid White!)
        scenePillsAdapter.submit(workspace.scenes, workspace.activeSceneId)

        // Bottom-Right Fade / Rekam / Start Streaming
        val transition = workspace.activeScene?.transition ?: SceneTransitionType.FADE
        binding.btnCycleTransition.text = when (transition) {
            SceneTransitionType.FADE -> "Fade"
            SceneTransitionType.SLIDE -> "Slide"
            SceneTransitionType.CUT -> "Cut"
        }

        if (workspace.recording.isRecording) {
            binding.btnRecordPill.setBackgroundResource(DesignR.drawable.bg_btn_crimson_pill)
            binding.tvRecordLabel.text = "REC ${SorotFormatters.formatDuration(workspace.recording.recordedSeconds)}"
        } else {
            binding.btnRecordPill.setBackgroundResource(DesignR.drawable.bg_btn_rekam_pill)
            binding.tvRecordLabel.text = "Rekam"
        }

        binding.tvPrimaryCtaLabel.text = if (isLive) "Stop Streaming" else "Start Streaming"
    }

    private fun adjustZoom(delta: Int) {
        val next = (binding.interactiveCanvas.canvasZoomPercent + delta).coerceIn(50, 100)
        binding.interactiveCanvas.canvasZoomPercent = next
        binding.tvZoomPercent.text = "$next%"
    }

    private fun selectRail(index: Int) {
        activeRailIndex = if (isWorkstationMode && index == 1) 0 else index
        updateRailVisibility()
    }

    private fun updateRailVisibility() {
        val railViews = listOf(binding.railSources, binding.railAudio, binding.railLagu, binding.railChat, binding.railStudio)
        railViews.forEachIndexed { idx, view ->
            if (idx == activeRailIndex) {
                view.setBackgroundResource(DesignR.drawable.bg_rail_item_active)
            } else {
                view.background = null
            }
        }
        binding.panelSources.isVisible = activeRailIndex == 0
        binding.panelLagu.isVisible = activeRailIndex == 2
        binding.panelChat.isVisible = activeRailIndex == 3
        binding.panelStudio.isVisible = activeRailIndex == 4
        if (!isWorkstationMode) {
            binding.panelAudio.isVisible = activeRailIndex == 1
        } else {
            binding.panelAudio.isVisible = true
        }
    }

    private fun styleModePill(view: TextView, selected: Boolean) {
        view.setBackgroundResource(
            if (selected) DesignR.drawable.bg_row_crimson_solid else DesignR.drawable.bg_scene_pill_inactive,
        )
        view.setTextColor(if (selected) 0xFFFFFFFF.toInt() else 0xFF94A3B8.toInt())
    }

    // ---- Authentic 2-Column Add Source Modal (step_19) ----------------------------------

    fun showAddSourceModal(): AlertDialog {
        val modalBinding = DialogAddSourceBinding.inflate(LayoutInflater.from(context))
        val dialog = MaterialAlertDialogBuilder(context)
            .setView(modalBinding.root)
            .create()

        var selectedIdx = 4 // Default "Display Capture" highlighted crimson-red just like step_19!

        fun bindRightColumn() {
            val item = AddSourceCatalog[selectedIdx]
            modalBinding.tvSelectedSourceTitle.text = item.displayTitle
            modalBinding.tvSelectedSourceDesc.text = item.description
            modalBinding.btnConfirmAddSource.text = "+ Add ${item.displayTitle}"
            val existing = latestWorkspace.activeScene?.sources?.filter { it.type == item.sourceType }.orEmpty()
            modalBinding.tvExistingSourcesBox.text = if (existing.isEmpty()) {
                "You have no existing sources of this type."
            } else {
                existing.joinToString("\n") { "• ${it.name}" }
            }
        }

        val optionAdapter = AddSourceOptionAdapter(
            items = AddSourceCatalog,
            initialSelected = selectedIdx,
            onSelected = { idx ->
                selectedIdx = idx
                bindRightColumn()
            },
        )
        modalBinding.rvSourceTypes.layoutManager = LinearLayoutManager(context)
        modalBinding.rvSourceTypes.adapter = optionAdapter
        bindRightColumn()

        modalBinding.btnConfirmAddSource.setOnClickListener {
            val chosen = AddSourceCatalog[selectedIdx]
            controller.addSourceToActiveScene(chosen.sourceType, customName = chosen.displayTitle)
            if (!modalBinding.cbMakeVisible.isChecked) {
                controller.state.value.selectedSourceId?.let(controller::toggleSourceVisibility)
            }
            dialog.dismiss()
        }
        modalBinding.btnCloseAddSource.setOnClickListener { dialog.dismiss() }
        dialog.show()
        return dialog
    }

    // ---- Authentic Cikoo Settings Modal (Mode HP Kentang + Live Theme Switcher, step_29) -

    fun showStudioSettingsModal(): AlertDialog {
        val sb = DialogStudioSettingsBinding.inflate(LayoutInflater.from(context))
        val dialog = MaterialAlertDialogBuilder(context)
            .setView(sb.root)
            .create()

        sb.cbModeHpKentang.isChecked = modeHpKentang
        sb.cbModeHpKentang.setOnCheckedChangeListener { _, checked ->
            modeHpKentang = checked
            if (checked) perfPreset = 0
            refreshSettingsPills(sb)
        }

        sb.pillPerfHemat.setOnClickListener { perfPreset = 0; refreshSettingsPills(sb) }
        sb.pillPerfSeimbang.setOnClickListener { perfPreset = 1; refreshSettingsPills(sb) }
        sb.pillPerfKualitas.setOnClickListener { perfPreset = 2; refreshSettingsPills(sb) }

        sb.pillPrioNormal.setOnClickListener { threadPriority = 0; refreshSettingsPills(sb) }
        sb.pillPrioTinggi.setOnClickListener { threadPriority = 1; refreshSettingsPills(sb) }
        sb.pillPrioSangatTinggi.setOnClickListener { threadPriority = 2; refreshSettingsPills(sb) }

        sb.pillTemaHitam.setOnClickListener { themeMode = 0; applyStudioTheme(); refreshSettingsPills(sb) }
        sb.pillTemaAbu.setOnClickListener { themeMode = 1; applyStudioTheme(); refreshSettingsPills(sb) }
        sb.pillTemaPekat.setOnClickListener { themeMode = 2; applyStudioTheme(); refreshSettingsPills(sb) }

        sb.btnOpenRtmpConfig.setOnClickListener {
            dialog.dismiss()
            onOpenStreamSettings()
        }
        sb.btnCloseSettings.setOnClickListener { dialog.dismiss() }

        refreshSettingsPills(sb)
        dialog.show()
        return dialog
    }

    private fun refreshSettingsPills(sb: DialogStudioSettingsBinding) {
        styleModePill(sb.pillPerfHemat, perfPreset == 0)
        styleModePill(sb.pillPerfSeimbang, perfPreset == 1)
        styleModePill(sb.pillPerfKualitas, perfPreset == 2)

        styleModePill(sb.pillPrioNormal, threadPriority == 0)
        styleModePill(sb.pillPrioTinggi, threadPriority == 1)
        styleModePill(sb.pillPrioSangatTinggi, threadPriority == 2)

        styleModePill(sb.pillTemaHitam, themeMode == 0)
        styleModePill(sb.pillTemaAbu, themeMode == 1)
        styleModePill(sb.pillTemaPekat, themeMode == 2)
    }

    private fun applyStudioTheme() {
        val bg = when (themeMode) {
            1 -> 0xFF1F2430.toInt() // Abu
            2 -> 0xFF000000.toInt() // Hitam pekat
            else -> 0xFF11141B.toInt() // Hitam
        }
        binding.studioRootContainer.setBackgroundColor(bg)
        binding.canvasStageArea.setBackgroundColor(bg)
    }

    private fun showSourcePropertiesDialog() {
        val src = latestWorkspace.activeScene?.sources?.firstOrNull { it.id == latestWorkspace.selectedSourceId } ?: return
        MaterialAlertDialogBuilder(context)
            .setTitle("Properties for '${src.name}'")
            .setMessage("Tipe: ${src.type.label}\nSkala: ${(src.scale * 100).toInt()}%\nPosisi: ${(src.posX * 100).toInt()}%, ${(src.posY * 100).toInt()}%")
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun showColorCorrectionDialog() {
        val presets = arrayOf("Default (Netral)", "Vivid Gaming (+Saturasi)", "Warm Studio", "Cool Cinema")
        MaterialAlertDialogBuilder(context)
            .setTitle("Filters · Color Correction")
            .setItems(presets) { _, which ->
                controller.updateLiveInfo(latestWorkspace.liveTopic, "Filter: ${presets[which]}")
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showSfxDialog() {
        val pads = latestWorkspace.soundEffects
        val labels = pads.map { it.label }.toTypedArray()
        MaterialAlertDialogBuilder(context)
            .setTitle("Lagu & Efek Suara")
            .setItems(labels) { _, which -> controller.triggerSoundEffect(pads[which].id) }
            .setNegativeButton("Close", null)
            .show()
    }

    // ---- Adapters -----------------------------------------------------------------------

    private class ScenePillsAdapter(
        private val onSelect: (String) -> Unit,
    ) : RecyclerView.Adapter<ScenePillsAdapter.VH>() {
        private var items: List<StudioScene> = emptyList()
        private var activeId: String = ""

        fun submit(list: List<StudioScene>, activeId: String) {
            this.items = list
            this.activeId = activeId
            notifyDataSetChanged()
        }

        class VH(val binding: ItemScenePillBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(ItemScenePillBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val scene = items[position]
            val active = scene.id == activeId
            holder.binding.tvScenePill.text = scene.name
            if (active) {
                holder.binding.tvScenePill.setBackgroundResource(DesignR.drawable.bg_scene_pill_active)
                holder.binding.tvScenePill.setTextColor(0xFF11141B.toInt())
            } else {
                holder.binding.tvScenePill.setBackgroundResource(DesignR.drawable.bg_scene_pill_inactive)
                holder.binding.tvScenePill.setTextColor(0xFFE2E8F0.toInt())
            }
            holder.binding.tvScenePill.setOnClickListener { onSelect(scene.id) }
        }
    }

    private class SourcesAdapter(
        private val onSelect: (String) -> Unit,
        private val onToggleVisible: (String) -> Unit,
        private val onToggleLock: (String) -> Unit,
    ) : RecyclerView.Adapter<SourcesAdapter.VH>() {

        private var items: List<SceneSource> = emptyList()
        private var selectedId: String? = null

        fun submit(list: List<SceneSource>, selectedId: String?) {
            this.items = list
            this.selectedId = selectedId
            notifyDataSetChanged()
        }

        class VH(val binding: ItemStudioSourceBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(ItemStudioSourceBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val src = items[position]
            val selected = src.id == selectedId
            val b = holder.binding
            b.sourceRowRoot.setBackgroundResource(
                if (selected) DesignR.drawable.bg_cta_glow else DesignR.drawable.bg_studio_card,
            )
            val (badgeBg, iconRes) = when (src.type) {
                SourceType.SCREEN_CAPTURE, SourceType.GAME_CAPTURE -> DesignR.drawable.bg_icon_badge_cyan to DesignR.drawable.ic_floating
                SourceType.CAMERA -> DesignR.drawable.bg_icon_badge_rose to DesignR.drawable.ic_videocam
                SourceType.LIVE_GOAL_WIDGET -> DesignR.drawable.bg_icon_badge_gold to DesignR.drawable.ic_gift
                SourceType.TEXT_OVERLAY -> DesignR.drawable.bg_icon_badge_indigo to DesignR.drawable.ic_edit
                else -> DesignR.drawable.bg_icon_badge_cyan to DesignR.drawable.ic_layers
            }
            b.sourceIconBadge.setBackgroundResource(if (selected) DesignR.drawable.bg_pill_dark else badgeBg)
            b.ivSourceIcon.setImageResource(iconRes)
            b.tvSourceName.text = src.name
            b.tvSourceName.setTextColor(0xFFF8FAFC.toInt())
            b.btnSourceVisible.imageTintList = ColorStateList.valueOf(
                if (src.visible) 0xFFFFFFFF.toInt() else 0xFF64748B.toInt(),
            )
            b.btnSourceLock.imageTintList = ColorStateList.valueOf(
                if (src.locked) SorotColors.StatusWarn else 0xFF94A3B8.toInt(),
            )
            b.sourceRowRoot.setOnClickListener { onSelect(src.id) }
            b.btnSourceVisible.setOnClickListener { onToggleVisible(src.id) }
            b.btnSourceLock.setOnClickListener { onToggleLock(src.id) }
        }
    }

    private class AudioAdapter(
        private val onVolumeChanged: (AudioChannelId, Float) -> Unit,
        private val onMuteToggle: (AudioChannelId) -> Unit,
    ) : RecyclerView.Adapter<AudioAdapter.VH>() {

        private var items: List<AudioChannelState> = emptyList()

        fun submit(list: List<AudioChannelState>) {
            this.items = list
            notifyDataSetChanged()
        }

        class VH(val binding: ItemAudioChannelBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(ItemAudioChannelBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val ch = items[position]
            val b = holder.binding
            b.tvChannelLabel.text = ch.label
            val (badgeRes, iconRes, tintColor, deviceHint) = when (ch.id) {
                AudioChannelId.MIC -> Quad(DesignR.drawable.bg_icon_badge_cyan, DesignR.drawable.ic_mic, 0xFF1CC5DC.toInt(), "Mic Internal / Bluetooth ▾")
                AudioChannelId.SPEAKER_SYSTEM -> Quad(DesignR.drawable.bg_icon_badge_indigo, DesignR.drawable.ic_volume_up, 0xFF818CF8.toInt(), "Audio Game & Sistem ▾")
                AudioChannelId.MEDIA_BGM -> Quad(DesignR.drawable.bg_icon_badge_rose, DesignR.drawable.ic_music, 0xFFFB7185.toInt(), "Efek Suara & BGM ▾")
            }
            b.channelIconBadge.setBackgroundResource(badgeRes)
            b.ivChannelIcon.setImageResource(iconRes)
            b.ivChannelIcon.imageTintList = ColorStateList.valueOf(tintColor)
            b.tvAudioDevice.text = deviceHint
            val pct = (ch.volume * 100).toInt()
            b.tvChannelVolume.text = if (ch.muted) "MUTE" else "$pct%"
            b.tvChannelVolume.setTextColor(if (ch.muted) 0xFFE11D48.toInt() else 0xFF1CC5DC.toInt())
            b.vuMeter.isMuted = ch.muted
            b.vuMeter.levelNormalized = ch.levelNormalized
            b.btnChannelMute.setImageResource(if (ch.muted) DesignR.drawable.ic_mic_off else DesignR.drawable.ic_volume_up)
            b.btnChannelMute.imageTintList = ColorStateList.valueOf(
                if (ch.muted) 0xFFE11D48.toInt() else 0xFFF8FAFC.toInt(),
            )
            b.btnChannelMute.setOnClickListener { onMuteToggle(ch.id) }
            b.seekChannelVolume.setOnSeekBarChangeListener(null)
            b.seekChannelVolume.progress = pct
            b.seekChannelVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) onVolumeChanged(ch.id, progress / 100f)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
    }

    private class AddSourceOptionAdapter(
        private val items: List<AddSourceCatalogEntry>,
        initialSelected: Int,
        private val onSelected: (Int) -> Unit,
    ) : RecyclerView.Adapter<AddSourceOptionAdapter.VH>() {

        private var selectedPos = initialSelected

        class VH(val binding: ItemAddSourceOptionBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(ItemAddSourceOptionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            val isSelected = position == selectedPos
            holder.binding.tvOptionName.text = item.displayTitle
            if (isSelected) {
                holder.binding.addSourceRow.setBackgroundResource(DesignR.drawable.bg_row_crimson_solid)
                holder.binding.tvOptionName.setTextColor(0xFFFFFFFF.toInt())
            } else {
                holder.binding.addSourceRow.background = null
                holder.binding.tvOptionName.setTextColor(0xFFCBD5E1.toInt())
            }
            holder.binding.addSourceRow.setOnClickListener {
                val prev = selectedPos
                selectedPos = holder.bindingAdapterPosition
                notifyItemChanged(prev)
                notifyItemChanged(selectedPos)
                onSelected(selectedPos)
            }
        }
    }

    private class ChatAdapter : RecyclerView.Adapter<ChatAdapter.VH>() {
        private var items: List<LiveComment> = emptyList()

        fun submit(list: List<LiveComment>) {
            this.items = list
            notifyDataSetChanged()
        }

        class VH(val binding: ItemLiveChatBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(ItemLiveChatBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            val b = holder.binding
            b.tvChatBadge.isVisible = item.isModerator || item.isVip
            if (item.isModerator) b.tvChatBadge.text = "MOD" else if (item.isVip) b.tvChatBadge.text = "VIP"
            val ssb = SpannableStringBuilder()
            ssb.append(item.authorName)
            ssb.setSpan(
                ForegroundColorSpan(if (item.isModerator) 0xFF1CC5DC.toInt() else 0xFF94A3B8.toInt()),
                0,
                item.authorName.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            ssb.setSpan(StyleSpan(Typeface.BOLD), 0, item.authorName.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            ssb.append("  ")
            ssb.append(item.body)
            b.tvChatLine.text = ssb
        }
    }
}
