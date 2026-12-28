package com.sorot.studio.core.database

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.database.repository.RoomBroadcastHistoryRepository
import com.sorot.studio.core.domain.model.TelemetryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RoomBroadcastHistoryRepositoryTest {

    private lateinit var db: SorotDatabase
    private lateinit var repo: RoomBroadcastHistoryRepository

    @Before
    fun setup() {
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, SorotDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = RoomBroadcastHistoryRepository(db.broadcastHistoryDao(), db.telemetrySnapshotDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `recovers partial summary from periodic telemetry snapshots after crash`() = runTest {
        repo.saveTelemetrySnapshot(
            broadcastId = "live-crash-1",
            ownerOpenId = "open-99",
            title = "Siaran Malam",
            category = "Musik",
            destinationLabel = "TikTok LIVE",
            startedAtEpochMs = 1_700_000_000_000L,
            point = TelemetryPoint(elapsedSeconds = 30L, viewerCount = 45, bitrateKbps = 2700, fps = 29.8f),
        )
        repo.saveTelemetrySnapshot(
            broadcastId = "live-crash-1",
            ownerOpenId = "open-99",
            title = "Siaran Malam",
            category = "Musik",
            destinationLabel = "TikTok LIVE",
            startedAtEpochMs = 1_700_000_000_000L,
            point = TelemetryPoint(elapsedSeconds = 60L, viewerCount = 82, bitrateKbps = 2900, fps = 30.0f),
        )

        val recovered = repo.findUnfinishedBroadcast("open-99")
        assertThat(recovered).isNotNull()
        assertThat(recovered!!.isPartialRecovery).isTrue()
        assertThat(recovered.peakViewers).isEqualTo(82)
        assertThat(recovered.durationSeconds).isEqualTo(60L)
        assertThat(recovered.averageBitrateKbps).isEqualTo(2800)

        repo.saveSummary(recovered)
        repo.clearUnfinishedSnapshots("live-crash-1")

        assertThat(repo.findUnfinishedBroadcast("open-99")).isNull()
        val history = repo.observeHistory("open-99").first()
        assertThat(history).hasSize(1)
        assertThat(history.first().id).isEqualTo("live-crash-1")
    }
}
