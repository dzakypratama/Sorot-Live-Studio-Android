package com.sorot.studio.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sorot.studio.core.database.entity.BlockedKeywordEntity
import com.sorot.studio.core.database.entity.BroadcastHistoryEntity
import com.sorot.studio.core.database.entity.OverlayPresetEntity
import com.sorot.studio.core.database.entity.TelemetrySnapshotEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BroadcastHistoryDao {
    @Query("SELECT * FROM broadcast_history WHERE ownerOpenId = :ownerOpenId ORDER BY startedAtEpochMs DESC")
    fun observeHistory(ownerOpenId: String): Flow<List<BroadcastHistoryEntity>>

    @Query("SELECT * FROM broadcast_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): BroadcastHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BroadcastHistoryEntity)

    @Query("DELETE FROM broadcast_history WHERE ownerOpenId = :ownerOpenId")
    suspend fun deleteAllForUser(ownerOpenId: String)
}

@Dao
interface TelemetrySnapshotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TelemetrySnapshotEntity)

    @Query("SELECT * FROM telemetry_snapshots WHERE ownerOpenId = :ownerOpenId ORDER BY startedAtEpochMs DESC, elapsedSeconds ASC")
    suspend fun getAllForUser(ownerOpenId: String): List<TelemetrySnapshotEntity>

    @Query("DELETE FROM telemetry_snapshots WHERE broadcastId = :broadcastId")
    suspend fun deleteForBroadcast(broadcastId: String)

    @Query("DELETE FROM telemetry_snapshots WHERE ownerOpenId = :ownerOpenId")
    suspend fun deleteAllForUser(ownerOpenId: String)
}

@Dao
interface BlockedKeywordDao {
    @Query("SELECT keyword FROM blocked_keywords ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BlockedKeywordEntity)

    @Query("DELETE FROM blocked_keywords WHERE keyword = :keyword")
    suspend fun delete(keyword: String)
}

@Dao
interface OverlayPresetDao {
    @Query("SELECT * FROM saved_overlay_presets ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<OverlayPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: OverlayPresetEntity)

    @Query("DELETE FROM saved_overlay_presets WHERE id = :id")
    suspend fun delete(id: String)
}
