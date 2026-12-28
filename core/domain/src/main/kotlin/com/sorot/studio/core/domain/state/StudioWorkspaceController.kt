package com.sorot.studio.core.domain.state

import com.sorot.studio.core.domain.model.ActivityFeedEntry
import com.sorot.studio.core.domain.model.AudioChannelId
import com.sorot.studio.core.domain.model.AudioChannelState
import com.sorot.studio.core.domain.model.CanvasLayoutMode
import com.sorot.studio.core.domain.model.CoHostParticipant
import com.sorot.studio.core.domain.model.CoHostStatus
import com.sorot.studio.core.domain.model.GifterRankEntry
import com.sorot.studio.core.domain.model.HighlightClip
import com.sorot.studio.core.domain.model.MonetizationGoal
import com.sorot.studio.core.domain.model.MultiGuestLayout
import com.sorot.studio.core.domain.model.PerformanceMetrics
import com.sorot.studio.core.domain.model.SceneSource
import com.sorot.studio.core.domain.model.SceneTransitionType
import com.sorot.studio.core.domain.model.SoundEffectPad
import com.sorot.studio.core.domain.model.SourceType
import com.sorot.studio.core.domain.model.StudioScene
import com.sorot.studio.core.domain.model.StudioWorkspaceState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StudioWorkspaceController @Inject constructor() {

    private val _state = MutableStateFlow(createDefaultWorkspace())
    val state: StateFlow<StudioWorkspaceState> = _state.asStateFlow()

    fun selectScene(sceneId: String) {
        _state.update { current ->
            if (current.scenes.none { it.id == sceneId }) current else {
                current.copy(
                    activeSceneId = sceneId,
                    selectedSourceId = null,
                    noticeBanner = "Beralih ke ${current.scenes.first { it.id == sceneId }.name}",
                )
            }
        }
    }

    fun addScene(name: String) {
        val clean = name.trim().ifEmpty { "Adegan ${_state.value.scenes.size + 1}" }
        val newScene = StudioScene(
            id = "scene-${UUID.randomUUID().toString().take(8)}",
            name = clean,
            transition = SceneTransitionType.FADE,
            sources = listOf(
                SceneSource(
                    id = "src-${UUID.randomUUID().toString().take(8)}",
                    name = "Kamera Utama",
                    type = SourceType.CAMERA,
                    zIndex = 0,
                ),
            ),
        )
        _state.update {
            it.copy(
                scenes = it.scenes + newScene,
                activeSceneId = newScene.id,
                selectedSourceId = null,
            )
        }
    }

    fun duplicateScene(sceneId: String) {
        _state.update { current ->
            val src = current.scenes.firstOrNull { it.id == sceneId } ?: return@update current
            val copy = src.copy(
                id = "scene-${UUID.randomUUID().toString().take(8)}",
                name = "${src.name} (Copy)",
                sources = src.sources.map { it.copy(id = "src-${UUID.randomUUID().toString().take(8)}") },
            )
            current.copy(
                scenes = current.scenes + copy,
                activeSceneId = copy.id,
                noticeBanner = "Adegan diduplikasi: ${copy.name}",
            )
        }
    }

    fun deleteScene(sceneId: String) {
        _state.update { current ->
            if (current.scenes.size <= 1) {
                return@update current.copy(noticeBanner = "Minimal harus ada 1 adegan.")
            }
            val remaining = current.scenes.filterNot { it.id == sceneId }
            val nextActive = if (current.activeSceneId == sceneId) remaining.first().id else current.activeSceneId
            current.copy(
                scenes = remaining,
                activeSceneId = nextActive,
                selectedSourceId = null,
            )
        }
    }

    fun renameScene(sceneId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        _state.update { current ->
            current.copy(
                scenes = current.scenes.map { if (it.id == sceneId) it.copy(name = clean.take(30)) else it },
            )
        }
    }

    fun setMultiGuestLayout(layout: MultiGuestLayout) {
        _state.update {
            it.copy(
                multiGuestLayout = layout,
                noticeBanner = "Tata letak Multi-Guest: ${layout.label}",
            )
        }
    }

    fun updateSceneTransition(transition: SceneTransitionType) {
        _state.update { current ->
            current.copy(
                scenes = current.scenes.map { scene ->
                    if (scene.id == current.activeSceneId) scene.copy(transition = transition) else scene
                },
            )
        }
    }

    fun addSourceToActiveScene(type: SourceType, customName: String = "", contentText: String = ""): Boolean {
        var added = false
        _state.update { current ->
            val active = current.activeScene ?: return@update current
            if (active.sources.size >= StudioScene.MAX_SOURCES_PER_SCENE) {
                return@update current.copy(
                    noticeBanner = "Maksimal ${StudioScene.MAX_SOURCES_PER_SCENE} sumber per adegan tercapai.",
                )
            }
            val nextIdx = (active.sources.maxOfOrNull { it.zIndex } ?: -1) + 1
            val defaultText = when (type) {
                SourceType.TEXT_OVERLAY -> contentText.ifBlank { current.liveTopic }
                SourceType.LIVE_GOAL_WIDGET -> "${current.monetizationGoal.title}: ${current.monetizationGoal.currentCount}/${current.monetizationGoal.targetCount}"
                else -> contentText
            }
            val source = SceneSource(
                id = "src-${UUID.randomUUID().toString().take(8)}",
                name = customName.ifBlank { "${type.label} ${active.sources.size + 1}" },
                type = type,
                posX = 0.5f,
                posY = (0.20f + (active.sources.size % 5) * 0.14f).coerceIn(0.15f, 0.82f),
                scale = 1.0f,
                zIndex = nextIdx,
                contentText = defaultText,
            )
            added = true
            current.copy(
                scenes = current.scenes.map { sc ->
                    if (sc.id == active.id) sc.copy(sources = sc.sources + source) else sc
                },
                selectedSourceId = source.id,
                noticeBanner = "Sumber \"${source.name}\" ditambahkan (${active.sources.size + 1}/20).",
            )
        }
        return added
    }

    fun selectSource(sourceId: String?) {
        _state.update { it.copy(selectedSourceId = sourceId) }
    }

    fun toggleSourceVisibility(sourceId: String) {
        updateActiveSceneSources { list ->
            list.map { if (it.id == sourceId) it.copy(visible = !it.visible) else it }
        }
    }

    fun toggleSourceLock(sourceId: String) {
        updateActiveSceneSources { list ->
            list.map { if (it.id == sourceId) it.copy(locked = !it.locked) else it }
        }
    }

    fun moveSource(sourceId: String, deltaX: Float, deltaY: Float) {
        var snappedX = false
        var snappedY = false
        updateActiveSceneSources { list ->
            list.map { src ->
                if (src.id != sourceId || src.locked) src else {
                    val rawX = (src.posX + deltaX).coerceIn(0.08f, 0.92f)
                    val rawY = (src.posY + deltaY).coerceIn(0.08f, 0.92f)
                    val finalX = if (kotlin.math.abs(rawX - 0.5f) < 0.025f) {
                        snappedX = true
                        0.5f
                    } else {
                        rawX
                    }
                    val finalY = if (kotlin.math.abs(rawY - 0.5f) < 0.025f) {
                        snappedY = true
                        0.5f
                    } else {
                        rawY
                    }
                    src.copy(posX = finalX, posY = finalY)
                }
            }
        }
        _state.update { it.copy(snapCenterXActive = snappedX, snapCenterYActive = snappedY) }
    }

    fun clearSnapGuides() {
        _state.update { it.copy(snapCenterXActive = false, snapCenterYActive = false) }
    }

    fun toggleClearDisplay() {
        _state.update { it.copy(clearDisplayEnabled = !it.clearDisplayEnabled) }
    }

    fun toggleDrawMode() {
        _state.update {
            val next = !it.drawModeEnabled
            it.copy(
                drawModeEnabled = next,
                noticeBanner = if (next) "Mode Draw aktif di kanvas." else "Mode Draw dimatikan.",
            )
        }
    }

    fun togglePoll(question: String = "Konten berikutnya pilih apa?") {
        _state.update {
            val next = if (it.pollActiveQuestion == null) question else null
            it.copy(
                pollActiveQuestion = next,
                noticeBanner = if (next != null) "Poll aktif: $next" else "Poll ditutup.",
            )
        }
    }

    fun toggleTreasureBox() {
        _state.update {
            val next = !it.treasureBoxActive
            it.copy(
                treasureBoxActive = next,
                noticeBanner = if (next) "Treasure Box dibuka untuk penonton!" else "Treasure Box ditutup.",
            )
        }
    }

    fun takeScreenshot() {
        _state.update {
            val count = it.screenshotCount + 1
            it.copy(
                screenshotCount = count,
                noticeBanner = "Screenshot #$count tersimpan dari kanvas pratinjau.",
            )
        }
    }

    fun appendActivity(type: String, actorName: String, detail: String) {
        val entry = ActivityFeedEntry(
            id = "act-${UUID.randomUUID().toString().take(8)}",
            type = type,
            actorName = actorName,
            detail = detail,
            timestampLabel = "Baru saja",
        )
        _state.update { it.copy(activityFeed = (listOf(entry) + it.activityFeed).take(40)) }
    }

    fun resizeSource(sourceId: String, newScale: Float) {
        updateActiveSceneSources { list ->
            list.map { src ->
                if (src.id != sourceId || src.locked) src else {
                    src.copy(scale = newScale.coerceIn(0.4f, 1.8f))
                }
            }
        }
    }

    fun reorderSource(sourceId: String, moveUp: Boolean) {
        updateActiveSceneSources { list ->
            val idx = list.indexOfFirst { it.id == sourceId }
            if (idx == -1) return@updateActiveSceneSources list
            val targetIdx = if (moveUp) idx + 1 else idx - 1
            if (targetIdx !in list.indices) return@updateActiveSceneSources list
            val mutable = list.toMutableList()
            val item = mutable.removeAt(idx)
            mutable.add(targetIdx, item)
            mutable.mapIndexed { i, src -> src.copy(zIndex = i) }
        }
    }

    fun removeSource(sourceId: String) {
        updateActiveSceneSources { list -> list.filterNot { it.id == sourceId } }
        _state.update { if (it.selectedSourceId == sourceId) it.copy(selectedSourceId = null) else it }
    }

    fun setLayoutMode(mode: CanvasLayoutMode) {
        _state.update { current ->
            val disableMobile = mode == CanvasLayoutMode.DUAL_LAYOUT
            current.copy(
                layoutMode = mode,
                mobileViewEnabled = if (disableMobile) false else current.mobileViewEnabled,
                noticeBanner = if (disableMobile && current.mobileViewEnabled) {
                    "Pratinjau seluler dinonaktifkan pada Tata Letak Ganda."
                } else {
                    null
                },
            )
        }
    }

    fun setDirectorMode(enabled: Boolean) {
        _state.update { current ->
            current.copy(
                directorModeEnabled = enabled,
                mobileViewEnabled = if (enabled) false else current.mobileViewEnabled,
                noticeBanner = if (enabled && current.mobileViewEnabled) {
                    "Pratinjau seluler tidak tersedia di Mode Director."
                } else {
                    null
                },
            )
        }
    }

    fun toggleMobileView(): Boolean {
        var enabledNow = false
        _state.update { current ->
            if (!current.isMobileViewAllowed) {
                return@update current.copy(
                    mobileViewEnabled = false,
                    noticeBanner = "Pratinjau seluler tidak tersedia di Mode Director atau Tata Letak Ganda.",
                )
            }
            enabledNow = !current.mobileViewEnabled
            current.copy(mobileViewEnabled = enabledNow, noticeBanner = null)
        }
        return enabledNow
    }

    fun updateLiveInfo(topic: String, description: String) {
        _state.update {
            it.copy(
                liveTopic = topic.take(80),
                liveDescription = description.take(240),
            )
        }
    }

    // --- Audio Mixer ---
    fun setChannelVolume(channelId: AudioChannelId, volume: Float) {
        _state.update { current ->
            current.copy(
                audioChannels = current.audioChannels.map { ch ->
                    if (ch.id == channelId) ch.copy(volume = volume.coerceIn(0f, 1f)) else ch
                },
            )
        }
    }

    fun toggleChannelMute(channelId: AudioChannelId) {
        _state.update { current ->
            current.copy(
                audioChannels = current.audioChannels.map { ch ->
                    if (ch.id == channelId) ch.copy(muted = !ch.muted) else ch
                },
            )
        }
    }

    fun toggleMicNoiseSuppression() {
        _state.update { current ->
            current.copy(
                audioChannels = current.audioChannels.map { ch ->
                    if (ch.id == AudioChannelId.MIC) ch.copy(noiseSuppression = !ch.noiseSuppression) else ch
                },
            )
        }
    }

    fun triggerSoundEffect(padId: String) {
        val pad = _state.value.soundEffects.firstOrNull { it.id == padId } ?: return
        _state.update {
            it.copy(
                lastTriggeredSfxLabel = "${pad.emoji} ${pad.label}",
                noticeBanner = "Efek suara diputar: ${pad.label}",
            )
        }
    }

    fun syncMicMeter(normalizedLevel: Float, micMuted: Boolean) {
        _state.update { current ->
            current.copy(
                audioChannels = current.audioChannels.map { ch ->
                    when (ch.id) {
                        AudioChannelId.MIC -> ch.copy(
                            muted = micMuted,
                            levelNormalized = if (micMuted) 0f else (normalizedLevel * ch.volume).coerceIn(0f, 1f),
                        )
                        AudioChannelId.SPEAKER_SYSTEM -> ch.copy(
                            levelNormalized = if (ch.muted) 0f else (0.28f * ch.volume).coerceIn(0f, 1f),
                        )
                        AudioChannelId.MEDIA_BGM -> ch.copy(
                            levelNormalized = if (ch.muted) 0f else (0.35f * ch.volume).coerceIn(0f, 1f),
                        )
                    }
                },
            )
        }
    }

    // --- Co-Hosting, Ranking & Monetization ---
    fun acceptCoHost(participantId: String) {
        _state.update { current ->
            current.copy(
                coHosts = current.coHosts.map {
                    if (it.id == participantId) it.copy(status = CoHostStatus.CONNECTED) else it
                },
                noticeBanner = "Co-Host terhubung ke panggung LIVE.",
            )
        }
    }

    fun disconnectCoHost(participantId: String) {
        _state.update { current ->
            current.copy(
                coHosts = current.coHosts.filterNot { it.id == participantId },
            )
        }
    }

    fun inviteCoHost(username: String) {
        val clean = username.trim().removePrefix("@")
        if (clean.isEmpty()) return
        val newGuest = CoHostParticipant(
            id = "cohost-${UUID.randomUUID().toString().take(6)}",
            displayName = clean.replaceFirstChar { it.uppercase() },
            username = clean,
            status = CoHostStatus.INVITED,
        )
        _state.update {
            it.copy(
                coHosts = it.coHosts + newGuest,
                noticeBanner = "Undangan co-host dikirim ke @$clean.",
            )
        }
    }

    fun updateMonetizationGoal(goal: MonetizationGoal) {
        _state.update { it.copy(monetizationGoal = goal) }
    }

    fun recordGiftForLeaderboard(senderName: String, senderHandle: String, coins: Int) {
        _state.update { current ->
            val existing = current.gifterRankings.toMutableList()
            val idx = existing.indexOfFirst { it.username.equals(senderHandle, ignoreCase = true) }
            if (idx >= 0) {
                val old = existing[idx]
                existing[idx] = old.copy(coins = old.coins + coins)
            } else {
                existing.add(GifterRankEntry(rank = 0, displayName = senderName, username = senderHandle, coins = coins))
            }
            val sorted = existing.sortedByDescending { it.coins }
                .take(10)
                .mapIndexed { i, entry -> entry.copy(rank = i + 1) }

            val updatedGoal = current.monetizationGoal.copy(
                currentCount = current.monetizationGoal.currentCount + 1,
            )
            current.copy(gifterRankings = sorted, monetizationGoal = updatedGoal)
        }
    }

    // --- Performance & Recording ---
    fun updatePerformance(metrics: PerformanceMetrics) {
        _state.update { it.copy(performance = metrics) }
    }

    fun toggleRecording() {
        _state.update { current ->
            val next = !current.recording.isRecording
            current.copy(
                recording = current.recording.copy(
                    isRecording = next,
                    recordedSeconds = if (next) 0L else current.recording.recordedSeconds,
                ),
                noticeBanner = if (next) "Rekaman lokal dimulai." else "Rekaman lokal disimpan.",
            )
        }
    }

    fun tickRecordingSecond() {
        _state.update { current ->
            if (!current.recording.isRecording) current else {
                current.copy(
                    recording = current.recording.copy(
                        recordedSeconds = current.recording.recordedSeconds + 1L,
                    ),
                )
            }
        }
    }

    fun captureHighlight(currentStreamSeconds: Long) {
        _state.update { current ->
            val nextNumber = current.recording.highlights.size + 1
            val clip = HighlightClip(
                id = "hl-${UUID.randomUUID().toString().take(8)}",
                label = "Momen Terbaik #$nextNumber",
                timestampSeconds = currentStreamSeconds,
                createdAtEpochMs = System.currentTimeMillis(),
            )
            current.copy(
                recording = current.recording.copy(highlights = listOf(clip) + current.recording.highlights),
                noticeBanner = "Sorotan disimpan pada ${currentStreamSeconds}d!",
            )
        }
    }

    fun dismissNotice() {
        _state.update { it.copy(noticeBanner = null) }
    }

    private fun updateActiveSceneSources(transform: (List<SceneSource>) -> List<SceneSource>) {
        _state.update { current ->
            val activeId = current.activeScene?.id ?: return@update current
            current.copy(
                scenes = current.scenes.map { sc ->
                    if (sc.id == activeId) sc.copy(sources = transform(sc.sources)) else sc
                },
            )
        }
    }

    private fun createDefaultWorkspace(): StudioWorkspaceState {
        val mainScene = StudioScene(
            id = "scene-main",
            name = "Adegan Utama",
            transition = SceneTransitionType.FADE,
            sources = listOf(
                SceneSource(
                    id = "src-cam-main",
                    name = "Kamera Depan 9:16",
                    type = SourceType.CAMERA,
                    zIndex = 0,
                ),
                SceneSource(
                    id = "src-title-main",
                    name = "Banner Judul LIVE",
                    type = SourceType.TEXT_OVERLAY,
                    posX = 0.5f,
                    posY = 0.16f,
                    scale = 1.0f,
                    zIndex = 1,
                    contentText = "Ngobrol & Q&A Sore Ini",
                ),
                SceneSource(
                    id = "src-logo-main",
                    name = "Brand Logo",
                    type = SourceType.IMAGE_LOGO,
                    posX = 0.84f,
                    posY = 0.14f,
                    scale = 1.0f,
                    zIndex = 2,
                ),
                SceneSource(
                    id = "src-goal-main",
                    name = "Target Mawar",
                    type = SourceType.LIVE_GOAL_WIDGET,
                    posX = 0.28f,
                    posY = 0.28f,
                    scale = 0.9f,
                    zIndex = 3,
                    contentText = "42 / 100 Mawar",
                ),
            ),
        )
        val brbScene = StudioScene(
            id = "scene-brb",
            name = "Istirahat Sebentar",
            transition = SceneTransitionType.SLIDE,
            sources = listOf(
                SceneSource(
                    id = "src-brb-text",
                    name = "Teks BRB",
                    type = SourceType.TEXT_OVERLAY,
                    posX = 0.5f,
                    posY = 0.5f,
                    scale = 1.2f,
                    zIndex = 0,
                    contentText = "Sebentar lagi kembali...",
                ),
            ),
        )
        val gamingScene = StudioScene(
            id = "scene-gaming",
            name = "Gameplay + Kamera",
            transition = SceneTransitionType.CUT,
            sources = listOf(
                SceneSource(
                    id = "src-screen-game",
                    name = "Tangkap Layar Game",
                    type = SourceType.SCREEN_CAPTURE,
                    posX = 0.5f,
                    posY = 0.5f,
                    zIndex = 0,
                ),
                SceneSource(
                    id = "src-facecam",
                    name = "Facecam Sudut",
                    type = SourceType.CAMERA,
                    posX = 0.80f,
                    posY = 0.22f,
                    scale = 0.55f,
                    zIndex = 1,
                ),
            ),
        )

        return StudioWorkspaceState(
            scenes = listOf(mainScene, gamingScene, brbScene),
            activeSceneId = mainScene.id,
            audioChannels = listOf(
                AudioChannelState(AudioChannelId.MIC, volume = 0.90f, levelNormalized = 0.42f),
                AudioChannelState(AudioChannelId.SPEAKER_SYSTEM, volume = 0.75f, levelNormalized = 0.22f),
                AudioChannelState(AudioChannelId.MEDIA_BGM, volume = 0.50f, levelNormalized = 0.30f),
            ),
            soundEffects = listOf(
                SoundEffectPad("sfx-clap", "Tepuk Tangan", "👏"),
                SoundEffectPad("sfx-laugh", "Tawa", "😂"),
                SoundEffectPad("sfx-drum", "Drumroll", "🥁"),
                SoundEffectPad("sfx-ding", "Ding!", "🔔"),
                SoundEffectPad("sfx-cheer", "Hore!", "🎉"),
                SoundEffectPad("sfx-horn", "Airhorn", "📢"),
            ),
            coHosts = listOf(
                CoHostParticipant("ch-1", "Nadia Musik", "nadiamusik", CoHostStatus.REQUESTING),
                CoHostParticipant("ch-2", "Fajar Tech", "fajartech", CoHostStatus.INVITED),
            ),
            gifterRankings = listOf(
                GifterRankEntry(1, "Sultan Kopi", "sultankopi", 1_450),
                GifterRankEntry(2, "Dina Pratama", "dinaprt", 620),
                GifterRankEntry(3, "Raka Gaming", "rakagm", 295),
            ),
            activityFeed = listOf(
                ActivityFeedEntry("act-1", "GIFT", "Sultan Kopi", "mengirim Singa Mini (99 koin)", "1m"),
                ActivityFeedEntry("act-2", "FOLLOW", "Salsa Nabila", "mulai mengikuti Anda", "2m"),
                ActivityFeedEntry("act-3", "SHARE", "Budi Santoso", "membagikan LIVE Anda", "4m"),
            ),
        )
    }
}
