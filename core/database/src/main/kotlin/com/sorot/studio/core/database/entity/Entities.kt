package com.sorot.studio.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "broadcast_history",
    indices = [Index(value = ["ownerOpenId", "startedAtEpochMs"])],
)
data class BroadcastHistoryEntity(
    @PrimaryKey val id: String,
    val ownerOpenId: String,
    val title: String,
    val category: String,
    val destinationLabel: String,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val durationSeconds: Long,
    val uniqueViewers: Int,
    val peakViewers: Int,
    val newFollowers: Int,
    val totalGiftCoins: Int,
    val totalComments: Int,
    val averageBitrateKbps: Int,
    val averageFps: Float,
    val isPartialRecovery: Boolean,
    val timelineJson: String,
)

@Entity(
    tableName = "telemetry_snapshots",
    indices = [Index(value = ["broadcastId"]), Index(value = ["ownerOpenId"])],
)
data class TelemetrySnapshotEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val broadcastId: String,
    val ownerOpenId: String,
    val title: String,
    val category: String,
    val destinationLabel: String,
    val startedAtEpochMs: Long,
    val elapsedSeconds: Long,
    val viewerCount: Int,
    val bitrateKbps: Int,
    val fps: Float,
)

@Entity(tableName = "blocked_keywords")
data class BlockedKeywordEntity(
    @PrimaryKey val keyword: String,
    val createdAtEpochMs: Long,
)

@Entity(tableName = "saved_overlay_presets")
data class OverlayPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val configJson: String,
    val updatedAtEpochMs: Long,
)
