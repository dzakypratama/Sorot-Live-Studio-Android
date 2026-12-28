package com.sorot.studio.core.database.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sorot.studio.core.database.dao.BroadcastHistoryDao
import com.sorot.studio.core.database.dao.OverlayPresetDao
import com.sorot.studio.core.database.dao.TelemetrySnapshotDao
import com.sorot.studio.core.database.entity.BroadcastHistoryEntity
import com.sorot.studio.core.database.entity.OverlayPresetEntity
import com.sorot.studio.core.database.entity.TelemetrySnapshotEntity
import com.sorot.studio.core.database.vault.SecureCredentialStore
import com.sorot.studio.core.domain.model.BroadcastSummary
import com.sorot.studio.core.domain.model.InteractionMode
import com.sorot.studio.core.domain.model.OverlayConfig
import com.sorot.studio.core.domain.model.OverlayLayoutMode
import com.sorot.studio.core.domain.model.SavedOverlayPreset
import com.sorot.studio.core.domain.model.StreamDestination
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.model.TelemetryPoint
import com.sorot.studio.core.domain.model.WatermarkCorner
import com.sorot.studio.core.domain.repository.BroadcastHistoryRepository
import com.sorot.studio.core.domain.repository.CredentialRepository
import com.sorot.studio.core.domain.repository.OverlayPresetRepository
import com.sorot.studio.core.domain.repository.PreferencesRepository
import com.sorot.studio.core.domain.repository.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class TelemetryPointDto(
    val elapsedSeconds: Long,
    val viewerCount: Int,
    val bitrateKbps: Int,
    val fps: Float,
)

@Serializable
private data class OverlayConfigDto(
    val layoutMode: String,
    val titleText: String,
    val titleEnabled: Boolean,
    val titlePositionY: Float,
    val renderCommentsInVideo: Boolean,
    val watermarkUri: String?,
    val watermarkCorner: String,
    val watermarkAlpha: Float,
)

@Singleton
class VaultCredentialRepository @Inject constructor(
    private val credentialStore: SecureCredentialStore,
) : CredentialRepository {
    override suspend fun saveTikTokDestination(
        ownerOpenId: String,
        destination: StreamDestination.TikTokCustomRtmp,
    ) {
        credentialStore.saveTikTokDestination(ownerOpenId, destination)
    }

    override suspend fun loadTikTokDestination(ownerOpenId: String): StreamDestination.TikTokCustomRtmp? =
        credentialStore.loadTikTokDestination(ownerOpenId)

    override suspend fun clearCredentialsForUser(ownerOpenId: String) {
        credentialStore.clearDestinationForUser(ownerOpenId)
    }
}

@Singleton
class RoomBroadcastHistoryRepository @Inject constructor(
    private val historyDao: BroadcastHistoryDao,
    private val snapshotDao: TelemetrySnapshotDao,
) : BroadcastHistoryRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override fun observeHistory(ownerOpenId: String): Flow<List<BroadcastSummary>> =
        historyDao.observeHistory(ownerOpenId).map { list -> list.map { it.toDomain() } }

    override suspend fun getSummaryById(id: String): BroadcastSummary? =
        historyDao.getById(id)?.toDomain()

    override suspend fun saveSummary(summary: BroadcastSummary) {
        val timelineJson = json.encodeToString(
            summary.timeline.map { TelemetryPointDto(it.elapsedSeconds, it.viewerCount, it.bitrateKbps, it.fps) },
        )
        historyDao.upsert(
            BroadcastHistoryEntity(
                id = summary.id,
                ownerOpenId = summary.ownerOpenId,
                title = summary.title,
                category = summary.category,
                destinationLabel = summary.destinationLabel,
                startedAtEpochMs = summary.startedAtEpochMs,
                endedAtEpochMs = summary.endedAtEpochMs,
                durationSeconds = summary.durationSeconds,
                uniqueViewers = summary.uniqueViewers,
                peakViewers = summary.peakViewers,
                newFollowers = summary.newFollowers,
                totalGiftCoins = summary.totalGiftCoins,
                totalComments = summary.totalComments,
                averageBitrateKbps = summary.averageBitrateKbps,
                averageFps = summary.averageFps,
                isPartialRecovery = summary.isPartialRecovery,
                timelineJson = timelineJson,
            ),
        )
    }

    override suspend fun saveTelemetrySnapshot(
        broadcastId: String,
        ownerOpenId: String,
        title: String,
        category: String,
        destinationLabel: String,
        startedAtEpochMs: Long,
        point: TelemetryPoint,
    ) {
        snapshotDao.insert(
            TelemetrySnapshotEntity(
                broadcastId = broadcastId,
                ownerOpenId = ownerOpenId,
                title = title,
                category = category,
                destinationLabel = destinationLabel,
                startedAtEpochMs = startedAtEpochMs,
                elapsedSeconds = point.elapsedSeconds,
                viewerCount = point.viewerCount,
                bitrateKbps = point.bitrateKbps,
                fps = point.fps,
            ),
        )
    }

    override suspend fun findUnfinishedBroadcast(ownerOpenId: String): BroadcastSummary? {
        val snapshots = snapshotDao.getAllForUser(ownerOpenId)
        if (snapshots.isEmpty()) return null
        val first = snapshots.first()
        val sameBroadcast = snapshots.filter { it.broadcastId == first.broadcastId }
        val timeline = sameBroadcast.map {
            TelemetryPoint(
                elapsedSeconds = it.elapsedSeconds,
                viewerCount = it.viewerCount,
                bitrateKbps = it.bitrateKbps,
                fps = it.fps,
            )
        }
        val maxElapsed = timeline.maxOfOrNull { it.elapsedSeconds } ?: 1L
        val peak = timeline.maxOfOrNull { it.viewerCount } ?: 0
        return BroadcastSummary(
            id = first.broadcastId,
            ownerOpenId = ownerOpenId,
            title = first.title,
            category = first.category,
            destinationLabel = first.destinationLabel,
            startedAtEpochMs = first.startedAtEpochMs,
            endedAtEpochMs = first.startedAtEpochMs + maxElapsed * 1000L,
            durationSeconds = maxElapsed.coerceAtLeast(1L),
            uniqueViewers = peak,
            peakViewers = peak,
            newFollowers = 0,
            totalGiftCoins = 0,
            totalComments = 0,
            averageBitrateKbps = timeline.map { it.bitrateKbps }.average().toInt(),
            averageFps = timeline.map { it.fps.toDouble() }.average().toFloat(),
            isPartialRecovery = true,
            timeline = timeline,
        )
    }

    override suspend fun clearUnfinishedSnapshots(broadcastId: String) {
        snapshotDao.deleteForBroadcast(broadcastId)
    }

    override suspend fun deleteAllForUser(ownerOpenId: String) {
        historyDao.deleteAllForUser(ownerOpenId)
        snapshotDao.deleteAllForUser(ownerOpenId)
    }

    private fun BroadcastHistoryEntity.toDomain(): BroadcastSummary {
        val points = runCatching {
            json.decodeFromString<List<TelemetryPointDto>>(timelineJson).map {
                TelemetryPoint(it.elapsedSeconds, it.viewerCount, it.bitrateKbps, it.fps)
            }
        }.getOrDefault(emptyList())
        return BroadcastSummary(
            id = id,
            ownerOpenId = ownerOpenId,
            title = title,
            category = category,
            destinationLabel = destinationLabel,
            startedAtEpochMs = startedAtEpochMs,
            endedAtEpochMs = endedAtEpochMs,
            durationSeconds = durationSeconds,
            uniqueViewers = uniqueViewers,
            peakViewers = peakViewers,
            newFollowers = newFollowers,
            totalGiftCoins = totalGiftCoins,
            totalComments = totalComments,
            averageBitrateKbps = averageBitrateKbps,
            averageFps = averageFps,
            isPartialRecovery = isPartialRecovery,
            timeline = points,
        )
    }
}

@Singleton
class RoomOverlayPresetRepository @Inject constructor(
    private val presetDao: OverlayPresetDao,
) : OverlayPresetRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override fun observePresets(): Flow<List<SavedOverlayPreset>> =
        presetDao.observeAll().map { entities ->
            entities.mapNotNull { entity ->
                runCatching {
                    val dto = json.decodeFromString<OverlayConfigDto>(entity.configJson)
                    SavedOverlayPreset(
                        id = entity.id,
                        name = entity.name,
                        config = OverlayConfig(
                            layoutMode = OverlayLayoutMode.valueOf(dto.layoutMode),
                            titleText = dto.titleText,
                            titleEnabled = dto.titleEnabled,
                            titlePositionY = dto.titlePositionY,
                            renderCommentsInVideo = dto.renderCommentsInVideo,
                            watermarkUri = dto.watermarkUri,
                            watermarkCorner = WatermarkCorner.valueOf(dto.watermarkCorner),
                            watermarkAlpha = dto.watermarkAlpha,
                        ),
                        updatedAtEpochMs = entity.updatedAtEpochMs,
                    )
                }.getOrNull()
            }
        }

    override suspend fun savePreset(preset: SavedOverlayPreset) {
        val dto = OverlayConfigDto(
            layoutMode = preset.config.layoutMode.name,
            titleText = preset.config.titleText,
            titleEnabled = preset.config.titleEnabled,
            titlePositionY = preset.config.titlePositionY,
            renderCommentsInVideo = preset.config.renderCommentsInVideo,
            watermarkUri = preset.config.watermarkUri,
            watermarkCorner = preset.config.watermarkCorner.name,
            watermarkAlpha = preset.config.watermarkAlpha,
        )
        presetDao.upsert(
            OverlayPresetEntity(
                id = preset.id,
                name = preset.name,
                configJson = json.encodeToString(dto),
                updatedAtEpochMs = preset.updatedAtEpochMs,
            ),
        )
    }

    override suspend fun deletePreset(id: String) {
        presetDao.delete(id)
    }
}

@Singleton
class DataStorePreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : PreferencesRepository {

    override val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
            guidelinesAccepted = prefs[KEY_GUIDELINES_ACCEPTED] ?: false,
            ageConfirmed18Plus = prefs[KEY_AGE_18_CONFIRMED] ?: false,
            preferredQualityId = prefs[KEY_QUALITY_ID] ?: StreamQualityProfile.TikTokPortrait720p.id,
            defaultInteractionMode = prefs[KEY_INTERACTION_MODE]?.let {
                runCatching { InteractionMode.valueOf(it) }.getOrNull()
            } ?: InteractionMode.RTMP_ONLY,
            reducedMotionPreferred = prefs[KEY_REDUCED_MOTION] ?: false,
        )
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[KEY_ONBOARDING_COMPLETED] = completed }
    }

    override suspend fun setGuidelinesAccepted(accepted: Boolean, ageConfirmed: Boolean) {
        dataStore.edit {
            it[KEY_GUIDELINES_ACCEPTED] = accepted
            it[KEY_AGE_18_CONFIRMED] = ageConfirmed
        }
    }

    override suspend fun setPreferredQualityId(qualityId: String) {
        dataStore.edit { it[KEY_QUALITY_ID] = qualityId }
    }

    override suspend fun setDefaultInteractionMode(mode: InteractionMode) {
        dataStore.edit { it[KEY_INTERACTION_MODE] = mode.name }
    }

    override suspend fun setReducedMotionPreferred(reduced: Boolean) {
        dataStore.edit { it[KEY_REDUCED_MOTION] = reduced }
    }

    companion object {
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_GUIDELINES_ACCEPTED = booleanPreferencesKey("guidelines_accepted")
        private val KEY_AGE_18_CONFIRMED = booleanPreferencesKey("age_18_confirmed")
        private val KEY_QUALITY_ID = stringPreferencesKey("preferred_quality_id")
        private val KEY_INTERACTION_MODE = stringPreferencesKey("default_interaction_mode")
        private val KEY_REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    }
}
