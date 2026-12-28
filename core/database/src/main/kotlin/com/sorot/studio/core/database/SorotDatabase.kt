package com.sorot.studio.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.sorot.studio.core.database.dao.BlockedKeywordDao
import com.sorot.studio.core.database.dao.BroadcastHistoryDao
import com.sorot.studio.core.database.dao.OverlayPresetDao
import com.sorot.studio.core.database.dao.TelemetrySnapshotDao
import com.sorot.studio.core.database.entity.BlockedKeywordEntity
import com.sorot.studio.core.database.entity.BroadcastHistoryEntity
import com.sorot.studio.core.database.entity.OverlayPresetEntity
import com.sorot.studio.core.database.entity.TelemetrySnapshotEntity

@Database(
    entities = [
        BroadcastHistoryEntity::class,
        TelemetrySnapshotEntity::class,
        BlockedKeywordEntity::class,
        OverlayPresetEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SorotDatabase : RoomDatabase() {
    abstract fun broadcastHistoryDao(): BroadcastHistoryDao
    abstract fun telemetrySnapshotDao(): TelemetrySnapshotDao
    abstract fun blockedKeywordDao(): BlockedKeywordDao
    abstract fun overlayPresetDao(): OverlayPresetDao
}
