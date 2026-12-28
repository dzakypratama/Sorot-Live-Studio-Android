package com.sorot.studio.core.domain.model

enum class CanvasLayoutMode(val label: String) {
    LANDSCAPE("Landscape 16:9"),
    PORTRAIT("Portrait 9:16"),
    DUAL_LAYOUT("Dual layout"),
}

enum class SceneTransitionType(val label: String) {
    FADE("Fade"),
    SLIDE("Slide"),
    CUT("Cut"),
}

enum class SourceType(val label: String) {
    CAMERA("Camera"),
    GAME_CAPTURE("Game capture"),
    SCREEN_CAPTURE("Display capture"),
    IMAGE_LOGO("Image"),
    TEXT_OVERLAY("Text"),
    BROWSER_SOURCE("Browser source"),
    LIVE_GOAL_WIDGET("LIVE goal"),
    CHAT_BOX_WIDGET("Chat box"),
    FRAME_EFFECT("Frame"),
}

data class SceneSource(
    val id: String,
    val name: String,
    val type: SourceType,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1.0f,
    val zIndex: Int = 0,
    val contentText: String = "",
)

data class StudioScene(
    val id: String,
    val name: String,
    val transition: SceneTransitionType = SceneTransitionType.FADE,
    val sources: List<SceneSource> = emptyList(),
) {
    companion object {
        const val MAX_SOURCES_PER_SCENE = 20
    }
}

enum class AudioChannelId(val label: String) {
    MIC("Microphone"),
    SPEAKER_SYSTEM("System audio"),
    MEDIA_BGM("Media & alerts"),
}

enum class MultiGuestLayout(val label: String) {
    SOLO("Solo"),
    BATTLE_1V1("1v1"),
    GRID_4("Grid 4"),
    GRID_6("Grid 6"),
}

data class AudioChannelState(
    val id: AudioChannelId,
    val label: String = id.label,
    val volume: Float = 1.0f,
    val muted: Boolean = false,
    val levelNormalized: Float = 0f,
    val noiseSuppression: Boolean = true,
    val echoCancellation: Boolean = true,
)

data class SoundEffectPad(
    val id: String,
    val label: String,
)

enum class CoHostStatus {
    REQUESTING,
    INVITED,
    CONNECTED,
}

data class CoHostParticipant(
    val id: String,
    val displayName: String,
    val username: String,
    val status: CoHostStatus,
)

data class GifterRankEntry(
    val rank: Int,
    val displayName: String,
    val username: String,
    val coins: Int,
)

data class MonetizationGoal(
    val title: String = "LIVE goal",
    val giftName: String = "Rose",
    val currentCount: Int = 0,
    val targetCount: Int = 100,
    val enabled: Boolean = true,
) {
    val progress: Float
        get() = if (targetCount <= 0) 0f else (currentCount.toFloat() / targetCount.toFloat()).coerceIn(0f, 1f)
}

data class PerformanceMetrics(
    val cpuUsagePercent: Int = 0,
    val memoryUsedMb: Int = 0,
    val fps: Float = 0f,
    val droppedFrames: Int = 0,
    val bitrateKbps: Int = 0,
    val rttMs: Long = 0L,
)

data class HighlightClip(
    val id: String,
    val label: String,
    val timestampSeconds: Long,
    val createdAtEpochMs: Long,
)

data class RecordingState(
    val isRecording: Boolean = false,
    val recordedSeconds: Long = 0L,
    val highlights: List<HighlightClip> = emptyList(),
)

enum class ActivityType {
    GIFT,
    FOLLOW,
    SHARE,
}

data class ActivityFeedEntry(
    val id: String,
    val type: ActivityType,
    val actorName: String,
    val detail: String,
    val timestampEpochMs: Long,
)

data class StudioWorkspaceState(
    val scenes: List<StudioScene> = emptyList(),
    val activeSceneId: String = "",
    val selectedSourceId: String? = null,
    val layoutMode: CanvasLayoutMode = CanvasLayoutMode.PORTRAIT,
    val directorModeEnabled: Boolean = false,
    val mobileViewEnabled: Boolean = false,
    val clearDisplayEnabled: Boolean = false,
    val snapCenterXActive: Boolean = false,
    val snapCenterYActive: Boolean = false,
    val drawModeEnabled: Boolean = false,
    val pollActiveQuestion: String? = null,
    val treasureBoxActive: Boolean = false,
    val screenshotCount: Int = 0,
    val liveTopic: String = "",
    val liveDescription: String = "",
    val audioChannels: List<AudioChannelState> = emptyList(),
    val soundEffects: List<SoundEffectPad> = emptyList(),
    val lastTriggeredSfxLabel: String? = null,
    val coHosts: List<CoHostParticipant> = emptyList(),
    val multiGuestLayout: MultiGuestLayout = MultiGuestLayout.SOLO,
    val gifterRankings: List<GifterRankEntry> = emptyList(),
    val activityFeed: List<ActivityFeedEntry> = emptyList(),
    val monetizationGoal: MonetizationGoal = MonetizationGoal(),
    val performance: PerformanceMetrics = PerformanceMetrics(),
    val recording: RecordingState = RecordingState(),
    val noticeBanner: String? = null,
) {
    val activeScene: StudioScene?
        get() = scenes.firstOrNull { it.id == activeSceneId } ?: scenes.firstOrNull()

    val isMobileViewAllowed: Boolean
        get() = !directorModeEnabled && layoutMode != CanvasLayoutMode.DUAL_LAYOUT

    val effectiveMobileView: Boolean
        get() = mobileViewEnabled && isMobileViewAllowed
}
