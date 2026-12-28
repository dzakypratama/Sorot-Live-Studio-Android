package com.sorot.studio.core.domain.model

enum class CanvasLayoutMode(val label: String) {
    PORTRAIT("Potret 9:16"),
    LANDSCAPE("Lanskap 16:9"),
    DUAL_LAYOUT("Tata Letak Ganda"),
}

enum class SceneTransitionType(val label: String) {
    FADE("Fade"),
    SLIDE("Geser"),
    CUT("Potong"),
}

enum class SourceType(val label: String) {
    CAMERA("Camera"),
    GAME_CAPTURE("Game Capture"),
    SCREEN_CAPTURE("Display Capture"),
    IMAGE_LOGO("Image"),
    TEXT_OVERLAY("Text"),
    BROWSER_SOURCE("Browser Source"),
    LIVE_GOAL_WIDGET("LIVE Goal Widget"),
    CHAT_BOX_WIDGET("Chat Overlay"),
    FRAME_EFFECT("Frame Effect"),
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
    SPEAKER_SYSTEM("System Audio"),
    MEDIA_BGM("Alerts / Widgets"),
}

enum class MultiGuestLayout(val label: String) {
    SOLO("Solo"),
    BATTLE_1V1("1v1 Battle"),
    GRID_4("4-Guest Grid"),
    GRID_6("6-Guest Grid"),
}

data class AudioChannelState(
    val id: AudioChannelId,
    val label: String = id.label,
    val volume: Float = 0.85f,
    val muted: Boolean = false,
    val levelNormalized: Float = 0.25f,
    val noiseSuppression: Boolean = true,
    val echoCancellation: Boolean = true,
)

data class SoundEffectPad(
    val id: String,
    val label: String,
    val emoji: String,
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
    val title: String = "Target Mawar Malam Ini",
    val giftName: String = "Mawar",
    val currentCount: Int = 42,
    val targetCount: Int = 100,
    val enabled: Boolean = true,
) {
    val progress: Float
        get() = if (targetCount <= 0) 0f else (currentCount.toFloat() / targetCount.toFloat()).coerceIn(0f, 1f)
}

data class PerformanceMetrics(
    val cpuUsagePercent: Int = 24,
    val memoryUsedMb: Int = 312,
    val memoryTotalMb: Int = 4096,
    val fps: Float = 30.0f,
    val droppedFrames: Int = 0,
    val bitrateKbps: Int = 2800,
    val rttMs: Long = 36L,
) {
    val memoryUsagePercent: Int
        get() = if (memoryTotalMb <= 0) 0 else ((memoryUsedMb * 100) / memoryTotalMb).coerceIn(0, 100)
}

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

data class ActivityFeedEntry(
    val id: String,
    val type: String,
    val actorName: String,
    val detail: String,
    val timestampLabel: String,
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
    val liveTopic: String = "Ngobrol & Q&A Sore Ini",
    val liveDescription: String = "Tanya jawab langsung, bahas setup live streaming Android 9:16.",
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
