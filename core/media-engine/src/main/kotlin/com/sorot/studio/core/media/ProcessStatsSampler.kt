package com.sorot.studio.core.media

import android.os.Debug
import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

data class ProcessStats(
    val cpuPercent: Int,
    val memoryMb: Int,
)

/**
 * Measures this app's own CPU and memory use. Android 8+ no longer exposes system-wide CPU
 * counters to apps, so we report the share of device CPU capacity consumed by this process,
 * derived from process CPU time over wall-clock time.
 */
@Singleton
class ProcessStatsSampler @Inject constructor() {

    private var lastCpuMs: Long = Process.getElapsedCpuTime()
    private var lastWallMs: Long = SystemClock.elapsedRealtime()
    private val cores: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    fun sample(): ProcessStats {
        val cpuNow = Process.getElapsedCpuTime()
        val wallNow = SystemClock.elapsedRealtime()
        val wallDelta = (wallNow - lastWallMs).coerceAtLeast(1L)
        val cpuDelta = (cpuNow - lastCpuMs).coerceAtLeast(0L)
        lastCpuMs = cpuNow
        lastWallMs = wallNow

        val cpu = ((cpuDelta * 100f) / (wallDelta * cores)).toInt().coerceIn(0, 100)
        val info = Debug.MemoryInfo()
        Debug.getMemoryInfo(info)
        val memoryMb = (info.totalPss / 1024).coerceAtLeast(0)
        return ProcessStats(cpuPercent = cpu, memoryMb = memoryMb)
    }

    fun statsFlow(intervalMs: Long = 2_000L): Flow<ProcessStats> = flow {
        while (true) {
            delay(intervalMs)
            emit(sample())
        }
    }
}
