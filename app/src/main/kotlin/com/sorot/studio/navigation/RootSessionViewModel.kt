package com.sorot.studio.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class RootSessionState(
    val initialized: Boolean = false,
    val session: AuthSession? = null,
    val onboardingCompleted: Boolean = false,
    val reducedMotion: Boolean = false,
)

@HiltViewModel
class RootSessionViewModel @Inject constructor(
    authRepository: AuthRepository,
    preferencesRepository: PreferencesRepository,
) : ViewModel() {
    val state: StateFlow<RootSessionState> = combine(
        authRepository.sessionFlow,
        preferencesRepository.preferencesFlow,
    ) { session, prefs ->
        RootSessionState(
            initialized = true,
            session = session,
            onboardingCompleted = prefs.onboardingCompleted,
            reducedMotion = prefs.reducedMotionPreferred,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RootSessionState(),
    )
}
