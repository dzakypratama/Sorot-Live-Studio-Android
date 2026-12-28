package com.sorot.studio.core.domain.state

import com.sorot.studio.core.domain.model.ActivityFeedEntry
import com.sorot.studio.core.domain.model.ActivityType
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
import kotlin.math.abs

/**
 * Single source of truth for the studio workspace (scenes, sources, mixer, panels).
 * Starts empty on purpose: nothing here is demo data. Gifters, activity, co-hosts and
 * performance numbers only appear once a real interaction source or the engine feeds them.
 */
@Singleton
class StudioWorkspaceController @Inject constructor() {

    private val _state = MutableStateFlow(createDefaultWorkspace())
    val state: StateFlow<StudioWorkspaceState> = _state.asStateFlow()

    // ---- Scenes -------------------------------------------------------------------------

    fun selectScene(sceneId: String) {
        _state.update { current ->
            if (current.scenes.none { it.id == sceneId }) current
            else current.copy(activeSceneId = sceneId, selectedSourceId = null)
        }
    }

    fun addScene(name: String = "") {
        _state.update { current ->
            val label = name.trim().ifEmpty { nextSceneName(current.scenes) }
            val scene = StudioScene(
                id = newId("scene"),
                name = label.take(30),
                transition = SceneTransitionType.FADE,
                sources = listOf(cameraSource()),
            )
            current.copy(scenes = current.scenes + scene, activeSceneId = scene.id, selectedSourceId = null)
        }
    }

    fun duplicateScene(sceneId: String) {
        _state.update { current ->
            val src = current.scenes.firstOrNull { it.id == sceneId } ?: return@update current
            val copy = src.copy(
                id = newId("scene"),
                name = "${src.name} copy".take(30),
                sources = src.sources.map { it.copy(id = newId("src")) },
            )
            current.copy(scenes = current.scenes + copy, activeSceneId = copy.id, selectedSourceId = null)
        }
    }

    fun deleteScene(sceneId: String) {
        _state.update { current ->
            if (current.scenes.size <= 1) {
                return@update current.copy(noticeBanner = "At least one scene is required.")
            }
            val remaining = current.scenes.filterNot { it.id == sceneId }
            val nextActive = if (current.activeSceneId == sceneId) remaining.first().id else current.activeSceneId
            current.copy(scenes = remaining, activeSceneId = nextActive, selectedSourceId = null)
        }
    }

    fun renameScene(sceneId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        _state.update { current ->
            current.copy(scenes = current.scenes.map { if (it.id == sceneId) it.copy(name = clean.take(30)) else it })
        }
    }

    fun updateSceneTransition(transition: SceneTransitionType) {
        _state.update { current ->
            current.copy(
                scenes = current.scenes.map { if (it.id == current.activeSceneId) it.copy(transition = transition) else it },
            )
        }
    }

    // ---- Sources ------------------------------------------------------------------------

    fun addSourceToActiveScene(type: SourceType, customName: String = "", contentText: String = ""): Boolean {
        var added = false
        _state.update { current ->
            val active = current.activeScene ?: return@update current
            if (active.sources.size >= StudioScene.MAX_SOURCES_PER_SCENE) {
                return@update current.copy(
                    noticeBanner = "Limit reached: ${StudioScene.MAX_SOURCES_PER_SCENE} sources per scene.",
                )
            }
            val sameType = active.sources.count { it.type == type }
            val (baseX, baseY) = when (type) {
                SourceType.TEXT_OVERLAY -> 0.50f to 0.24f
                SourceType.LIVE_GOAL_WIDGET -> 0.50f to 0.72f
                SourceType.CHAT_BOX_WIDGET -> 0.50f to 0.48f
                SourceType.IMAGE_LOGO -> 0.84f to 0.18f
                else -> 0.50f to 0.50f
            }
            var candidateY = baseY
            val others = active.sources.filter { it.type != SourceType.CAMERA }
            repeat(6) {
                if (others.any { abs(it.posX - baseX) < 0.06f && abs(it.posY - candidateY) < 0.11f }) {
                    candidateY += 0.14f
                    if (candidateY > 0.82f) candidateY = 0.20f
                }
            }
            val source = SceneSource(
                id = newId("src"),
                name = customName.ifBlank { if (sameType == 0) type.label else "${type.label} ${sameType + 1}" },
                type = type,
                posX = baseX,
                posY = candidateY.coerceIn(0.16f, 0.84f),
                zIndex = (active.sources.maxOfOrNull { it.zIndex } ?: -1) + 1,
                contentText = when (type) {
                    SourceType.TEXT_OVERLAY -> contentText.ifBlank { current.liveTopic.ifBlank { "Your text" } }
                    else -> contentText
                },
            )
            added = true
            current.copy(
                scenes = current.scenes.map { if (it.id == active.id) it.copy(sources = it.sources + source) else it },
                selectedSourceId = source.id,
            )
        }
        return added
    }

    fun selectSource(sourceId: String?) {
        _state.update { it.copy(selectedSourceId = sourceId) }
    }

    fun toggleSourceVisibility(sourceId: String) {
        updateActiveSceneSources { list -> list.map { if (it.id == sourceId) it.copy(visible = !it.visible) else it } }
    }

    fun toggleSourceLock(sourceId: String) {
        updateActiveSceneSources { list -> list.map { if (it.id == sourceId) it.copy(locked = !it.locked) else it } }
    }

    /** Moves a source by a fraction of the canvas and snaps to the canvas centre guides. */
    fun moveSource(sourceId: String, deltaX: Float, deltaY: Float) {
        var snappedX = false
        var snappedY = false
        updateActiveSceneSources { list ->
            list.map { src ->
                if (src.id != sourceId || src.locked) {
                    src
                } else {
                    var x = (src.posX + deltaX).coerceIn(0.05f, 0.95f)
                    var y = (src.posY + deltaY).coerceIn(0.05f, 0.95f)
                    if (abs(x - 0.5f) < SNAP_THRESHOLD) {
                        x = 0.5f
                        snappedX = true
                    }
                    if (abs(y - 0.5f) < SNAP_THRESHOLD) {
                        y = 0.5f
                        snappedY = true
                    }
                    src.copy(posX = x, posY = y)
                }
            }
        }
        _state.update { it.copy(snapCenterXActive = snappedX, snapCenterYActive = snappedY) }
    }

    fun clearSnapGuides() {
        _state.update { it.copy(snapCenterXActive = false, snapCenterYActive = false) }
    }

    fun resizeSource(sourceId: String, newScale: Float) {
        updateActiveSceneSources { list ->
            list.map { src -> if (src.id != sourceId || src.locked) src else src.copy(scale = newScale.coerceIn(0.4f, 2.4f)) }
        }
    }

    /** Index 0 is the bottom layer. `moveUp` raises the layer one step toward the top. */
    fun reorderSource(sourceId: String, moveUp: Boolean) {
        updateActiveSceneSources { list ->
            val ordered = list.sortedBy { it.zIndex }
            val idx = ordered.indexOfFirst { it.id == sourceId }
            val target = if (moveUp) idx + 1 else idx - 1
            if (idx == -1 || target !in ordered.indices) return@updateActiveSceneSources list
            val mutable = ordered.toMutableList()
            mutable.add(target, mutable.removeAt(idx))
            mutable.mapIndexed { i, src -> src.copy(zIndex = i) }
        }
    }

    fun removeSource(sourceId: String) {
        updateActiveSceneSources { list -> list.filterNot { it.id == sourceId } }
        _state.update { if (it.selectedSourceId == sourceId) it.copy(selectedSourceId = null) else it }
    }

    // ---- Canvas modes -------------------------------------------------------------------

    fun setLayoutMode(mode: CanvasLayoutMode) {
        _state.update { current ->
            val dual = mode == CanvasLayoutMode.DUAL_LAYOUT
            current.copy(
                layoutMode = mode,
                mobileViewEnabled = if (dual) false else current.mobileViewEnabled,
                noticeBanner = if (dual && current.mobileViewEnabled) "Mobile view isn't available in dual layout." else null,
            )
        }
    }

    fun setDirectorMode(enabled: Boolean) {
        _state.update { current ->
            current.copy(
                directorModeEnabled = enabled,
                mobileViewEnabled = if (enabled) false else current.mobileViewEnabled,
                noticeBanner = if (enabled && current.mobileViewEnabled) "Mobile view isn't available in director mode." else null,
            )
        }
    }

    fun toggleMobileView(): Boolean {
        var enabledNow = false
        _state.update { current ->
            if (!current.isMobileViewAllowed) {
                return@update current.copy(
                    mobileViewEnabled = false,
                    noticeBanner = "Mobile view isn't available in director mode or dual layout.",
                )
            }
            enabledNow = !current.mobileViewEnabled
            current.copy(mobileViewEnabled = enabledNow, noticeBanner = null)
        }
        return enabledNow
    }

    fun toggleClearDisplay() {
        _state.update { it.copy(clearDisplayEnabled = !it.clearDisplayEnabled) }
    }

    fun toggleDrawMode() {
        _state.update { it.copy(drawModeEnabled = !it.drawModeEnabled) }
    }

    fun togglePoll(question: String = "Which topic should we cover next?") {
        _state.update {
            val next = if (it.pollActiveQuestion == null) question else null
            it.copy(pollActiveQuestion = next, noticeBanner = if (next != null) "Poll started." else "Poll ended.")
        }
    }

    fun toggleTreasureBox() {
        _state.update {
            val next = !it.treasureBoxActive
            it.copy(treasureBoxActive = next, noticeBanner = if (next) "Treasure box opened." else "Treasure box closed.")
        }
    }

    fun takeScreenshot() {
        _state.update {
            val count = it.screenshotCount + 1
            it.copy(screenshotCount = count, noticeBanner = "Screenshot saved.")
        }
    }

    fun updateLiveInfo(topic: String, description: String) {
        _state.update { it.copy(liveTopic = topic.take(80), liveDescription = description.take(240)) }
    }

    // ---- Audio mixer --------------------------------------------------------------------

    fun setChannelVolume(channelId: AudioChannelId, volume: Float) {
        _state.update { current ->
            current.copy(
                audioChannels = current.audioChannels.map { if (it.id == channelId) it.copy(volume = volume.coerceIn(0f, 1f)) else it },
            )
        }
    }

    fun toggleChannelMute(channelId: AudioChannelId) {
        _state.update { current ->
            current.copy(
                audioChannels = current.audioChannels.map { if (it.id == channelId) it.copy(muted = !it.muted) else it },
            )
        }
    }

    fun toggleMicNoiseSuppression() {
        _state.update { current ->
            current.copy(
                audioChannels = current.audioChannels.map {
                    if (it.id == AudioChannelId.MIC) it.copy(noiseSuppression = !it.noiseSuppression) else it
                },
            )
        }
    }

    fun triggerSoundEffect(padId: String) {
        val pad = _state.value.soundEffects.firstOrNull { it.id == padId } ?: return
        _state.update { it.copy(lastTriggeredSfxLabel = pad.label, noticeBanner = "Playing ${pad.label}") }
    }

    /** Only the microphone has a real level source; other channels stay at zero until one is attached. */
    fun syncMicMeter(normalizedLevel: Float, micMuted: Boolean) {
        _state.update { current ->
            current.copy(
                audioChannels = current.audioChannels.map { ch ->
                    if (ch.id == AudioChannelId.MIC) {
                        ch.copy(muted = micMuted, levelNormalized = if (micMuted) 0f else (normalizedLevel * ch.volume).coerceIn(0f, 1f))
                    } else {
                        ch
                    }
                },
            )
        }
    }

    // ---- Co-host, rank, goal ------------------------------------------------------------

    fun acceptCoHost(participantId: String) {
        _state.update { current ->
            current.copy(
                coHosts = current.coHosts.map { if (it.id == participantId) it.copy(status = CoHostStatus.CONNECTED) else it },
            )
        }
    }

    fun disconnectCoHost(participantId: String) {
        _state.update { current -> current.copy(coHosts = current.coHosts.filterNot { it.id == participantId }) }
    }

    fun inviteCoHost(username: String) {
        val clean = username.trim().removePrefix("@")
        if (clean.isEmpty()) return
        val guest = CoHostParticipant(
            id = newId("cohost"),
            displayName = clean,
            username = clean,
            status = CoHostStatus.INVITED,
        )
        _state.update { it.copy(coHosts = it.coHosts + guest, noticeBanner = "Invite sent to @$clean.") }
    }

    fun setMultiGuestLayout(layout: MultiGuestLayout) {
        _state.update { it.copy(multiGuestLayout = layout) }
    }

    fun updateMonetizationGoal(goal: MonetizationGoal) {
        _state.update { it.copy(monetizationGoal = goal) }
    }

    fun recordGiftForLeaderboard(senderName: String, senderHandle: String, coins: Int, giftCount: Int = 1) {
        _state.update { current ->
            val entries = current.gifterRankings.toMutableList()
            val idx = entries.indexOfFirst { it.username.equals(senderHandle, ignoreCase = true) }
            if (idx >= 0) {
                entries[idx] = entries[idx].copy(coins = entries[idx].coins + coins)
            } else {
                entries.add(GifterRankEntry(rank = 0, displayName = senderName, username = senderHandle, coins = coins))
            }
            val ranked = entries.sortedByDescending { it.coins }.take(10).mapIndexed { i, e -> e.copy(rank = i + 1) }
            current.copy(
                gifterRankings = ranked,
                monetizationGoal = current.monetizationGoal.copy(
                    currentCount = current.monetizationGoal.currentCount + giftCount.coerceAtLeast(1),
                ),
            )
        }
    }

    fun appendActivity(type: ActivityType, actorName: String, detail: String, nowEpochMs: Long = System.currentTimeMillis()) {
        val entry = ActivityFeedEntry(newId("act"), type, actorName, detail, nowEpochMs)
        _state.update { it.copy(activityFeed = (listOf(entry) + it.activityFeed).take(50)) }
    }

    // ---- Performance & recording --------------------------------------------------------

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
                noticeBanner = if (next) "Recording started." else "Recording saved.",
            )
        }
    }

    fun tickRecordingSecond() {
        _state.update { current ->
            if (!current.recording.isRecording) current
            else current.copy(recording = current.recording.copy(recordedSeconds = current.recording.recordedSeconds + 1L))
        }
    }

    fun captureHighlight(currentStreamSeconds: Long) {
        _state.update { current ->
            val clip = HighlightClip(
                id = newId("hl"),
                label = "Highlight ${current.recording.highlights.size + 1}",
                timestampSeconds = currentStreamSeconds,
                createdAtEpochMs = System.currentTimeMillis(),
            )
            current.copy(
                recording = current.recording.copy(highlights = listOf(clip) + current.recording.highlights),
                noticeBanner = "Highlight saved.",
            )
        }
    }

    fun dismissNotice() {
        _state.update { it.copy(noticeBanner = null) }
    }

    // ---- Internals ----------------------------------------------------------------------

    private fun updateActiveSceneSources(transform: (List<SceneSource>) -> List<SceneSource>) {
        _state.update { current ->
            val activeId = current.activeScene?.id ?: return@update current
            current.copy(scenes = current.scenes.map { if (it.id == activeId) it.copy(sources = transform(it.sources)) else it })
        }
    }

    private fun newId(prefix: String) = "$prefix-${UUID.randomUUID().toString().take(8)}"

    private fun nextSceneName(scenes: List<StudioScene>): String {
        var n = scenes.size + 1
        while (scenes.any { it.name == "Scene $n" }) n++
        return "Scene $n"
    }

    private fun cameraSource() = SceneSource(
        id = newId("src"),
        name = "Camera",
        type = SourceType.CAMERA,
        zIndex = 0,
    )

    private fun createDefaultWorkspace(): StudioWorkspaceState {
        val startingSoon = StudioScene(
            id = "scene-starting",
            name = "Starting Soon",
            transition = SceneTransitionType.FADE,
            sources = listOf(cameraSource().copy(id = "src-camera-start")),
        )
        val gameplay = StudioScene(
            id = "scene-gameplay",
            name = "Gameplay",
            transition = SceneTransitionType.FADE,
            sources = listOf(
                cameraSource().copy(id = "src-camera-1", name = "Tangkap Layar HP", type = SourceType.SCREEN_CAPTURE),
            ),
        )
        val facecam = StudioScene(
            id = "scene-facecam",
            name = "Facecam",
            transition = SceneTransitionType.FADE,
            sources = listOf(cameraSource().copy(id = "src-camera-face")),
        )
        val brb = StudioScene(
            id = "scene-brb",
            name = "Be Right Back",
            transition = SceneTransitionType.FADE,
            sources = listOf(cameraSource().copy(id = "src-camera-brb")),
        )
        val ending = StudioScene(
            id = "scene-ending",
            name = "Ending Stream",
            transition = SceneTransitionType.FADE,
            sources = listOf(cameraSource().copy(id = "src-camera-end")),
        )
        return StudioWorkspaceState(
            scenes = listOf(startingSoon, gameplay, facecam, brb, ending),
            activeSceneId = gameplay.id,
            audioChannels = listOf(
                AudioChannelState(AudioChannelId.MIC, label = "Mikrofon HP", volume = 0.85f),
                AudioChannelState(AudioChannelId.SPEAKER_SYSTEM, label = "Audio Internal", volume = 0.72f),
                AudioChannelState(AudioChannelId.MEDIA_BGM, label = "Media & Lagu", volume = 0.60f),
            ),
            soundEffects = listOf(
                SoundEffectPad("sfx-applause", "Applause"),
                SoundEffectPad("sfx-laugh", "Laugh"),
                SoundEffectPad("sfx-drumroll", "Drumroll"),
                SoundEffectPad("sfx-ding", "Ding"),
                SoundEffectPad("sfx-cheer", "Cheer"),
                SoundEffectPad("sfx-airhorn", "Air horn"),
            ),
        )
    }

    private companion object {
        const val SNAP_THRESHOLD = 0.02f
    }
}
