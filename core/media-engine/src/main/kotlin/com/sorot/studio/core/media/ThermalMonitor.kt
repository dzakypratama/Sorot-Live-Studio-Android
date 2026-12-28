package com.sorot.studio.core.media

import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.sorot.studio.core.domain.model.ThermalLevel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ThermalAction(
    val level: ThermalLevel,
    val shouldReduceMotion: Boolean,
    val shouldCapBitrateBy20Percent: Boolean,
    val shouldFallbackTo540p24fps: Boolean,
    val shouldStopStreamForSafety: Boolean,
)

object ThermalPolicyEvaluator {
    fun evaluate(level: ThermalLevel): ThermalAction = when (level) {
        ThermalLevel.NONE, ThermalLevel.LIGHT -> ThermalAction(
            level = level,
            shouldReduceMotion = false,
            shouldCapBitrateBy20Percent = false,
            shouldFallbackTo540p24fps = false,
            shouldStopStreamForSafety = false,
        )
        ThermalLevel.MODERATE -> ThermalAction(
            level = level,
            shouldReduceMotion = true,
            shouldCapBitrateBy20Percent = true,
            shouldFallbackTo540p24fps = false,
            shouldStopStreamForSafety = false,
        )
        ThermalLevel.SEVERE -> ThermalAction(
            level = level,
            shouldReduceMotion = true,
            shouldCapBitrateBy20Percent = true,
            shouldFallbackTo540p24fps = true,
            shouldStopStreamForSafety = false,
        )
        ThermalLevel.CRITICAL -> ThermalAction(
            level = level,
            shouldReduceMotion = true,
            shouldCapBitrateBy20Percent = true,
            shouldFallbackTo540p24fps = true,
            shouldStopStreamForSafety = true,
        )
    }
}

@Singleton
class ThermalMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val _thermalLevel = MutableStateFlow(ThermalLevel.NONE)
    val thermalLevel: StateFlow<ThermalLevel> = _thermalLevel.asStateFlow()

    private var listenerRegistered = false
    private var thermalListener: Any? = null

    fun startMonitoring() {
        if (listenerRegistered || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        _thermalLevel.value = mapStatus(pm.currentThermalStatus)
        val listener = PowerManager.OnThermalStatusChangedListener { status ->
            _thermalLevel.value = mapStatus(status)
        }
        pm.addThermalStatusListener(listener)
        thermalListener = listener
        listenerRegistered = true
    }

    fun stopMonitoring() {
        if (!listenerRegistered || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        (thermalListener as? PowerManager.OnThermalStatusChangedListener)?.let {
            pm.removeThermalStatusListener(it)
        }
        thermalListener = null
        listenerRegistered = false
    }

    private fun mapStatus(status: Int): ThermalLevel = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NONE
        PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
        PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
        PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
        else -> ThermalLevel.CRITICAL
    }
}
