package com.sorot.studio.feature.auth

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.PreferencesRepository
import com.sorot.studio.core.domain.usecase.DeleteAccountUseCase
import com.sorot.studio.core.domain.usecase.HandleTikTokAuthCallbackUseCase
import com.sorot.studio.core.domain.usecase.SignInWithTikTokUseCase
import com.sorot.studio.core.domain.usecase.SignOutAndRevokeUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Named

data class AuthUiState(
    val session: AuthSession? = null,
    val isLoading: Boolean = false,
    val guidelinesAccepted: Boolean = false,
    val ageConfirmed18Plus: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val showDeleteDialog: Boolean = false,
    val isDebugBuild: Boolean = false,
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val preferencesRepository: PreferencesRepository,
    private val signInWithTikTokUseCase: SignInWithTikTokUseCase,
    private val handleTikTokAuthCallbackUseCase: HandleTikTokAuthCallbackUseCase,
    private val signOutAndRevokeUseCase: SignOutAndRevokeUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase,
    private val oAuthLauncher: TikTokOAuthLauncher,
    @Named("tiktok_redirect_uri") private val redirectUri: String,
    @Named("is_debug_build") private val isDebugBuild: Boolean,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState(isDebugBuild = isDebugBuild))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.sessionFlow.collectLatest { session ->
                _uiState.update { it.copy(session = session) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collectLatest { prefs ->
                _uiState.update {
                    it.copy(
                        guidelinesAccepted = prefs.guidelinesAccepted,
                        ageConfirmed18Plus = prefs.ageConfirmed18Plus,
                    )
                }
            }
        }
        viewModelScope.launch {
            TikTokAuthCallbackBus.callbacks.collectLatest { payload ->
                processOAuthCallback(payload)
            }
        }
    }

    fun toggleGuidelinesAccepted(accepted: Boolean) {
        _uiState.update { it.copy(guidelinesAccepted = accepted, errorMessage = null) }
    }

    fun toggleAgeConfirmed(confirmed: Boolean) {
        _uiState.update { it.copy(ageConfirmed18Plus = confirmed, errorMessage = null) }
    }

    fun startTikTokLogin(activity: Activity) {
        val current = _uiState.value
        if (!current.guidelinesAccepted || !current.ageConfirmed18Plus) {
            _uiState.update {
                it.copy(errorMessage = "Setujui Pedoman Komunitas & konfirmasi usia 18+ terlebih dahulu.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            preferencesRepository.setGuidelinesAccepted(true, true)
            if (!oAuthLauncher.hasValidClientKey(activity)) {
                // Prevent sending placeholder client_key to TikTok OAuth (which causes TikTok client_key error).
                // Enter Creator Studio directly so user can stream via TikTok LIVE Custom RTMP/RTMPS immediately.
                when (val res = signInWithTikTokUseCase.signInDemo()) {
                    is AppResult.Success -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            infoMessage = "Masuk Studio Langsung (siap pakai TikTok LIVE Custom RTMP/RTMPS).",
                        )
                    }
                    is AppResult.Failure -> _uiState.update {
                        it.copy(isLoading = false, errorMessage = res.error.userMessage)
                    }
                }
                return@launch
            }
            val challenge = signInWithTikTokUseCase.prepareOAuthChallenge()
            oAuthLauncher.launch(activity, challenge)
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun hasValidTikTokClientKey(activity: Activity): Boolean = oAuthLauncher.hasValidClientKey(activity)

    fun saveCustomTikTokClientKey(activity: Activity, key: String) {
        oAuthLauncher.saveCustomClientKey(activity, key)
        _uiState.update {
            it.copy(
                errorMessage = null,
                infoMessage = if (oAuthLauncher.hasValidClientKey(activity)) {
                    "TikTok Client Key tersimpan. Ketuk Masuk dengan TikTok untuk OAuth resmi."
                } else {
                    "Client Key direset ke mode Studio Langsung."
                },
            )
        }
    }

    fun getCurrentClientKeyForDisplay(activity: Activity): String =
        oAuthLauncher.getEffectiveClientKey(activity)

    fun signInWithDemoAccount() {
        val current = _uiState.value
        if (!current.guidelinesAccepted || !current.ageConfirmed18Plus) {
            _uiState.update {
                it.copy(errorMessage = "Setujui Pedoman Komunitas & konfirmasi usia 18+ terlebih dahulu.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            preferencesRepository.setGuidelinesAccepted(true, true)
            when (val res = signInWithTikTokUseCase.signInDemo()) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isLoading = false, infoMessage = "Masuk ke Akun Demo TikTok.")
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.error.userMessage)
                }
            }
        }
    }

    private fun processOAuthCallback(payload: TikTokOAuthCallbackPayload) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = handleTikTokAuthCallbackUseCase(
                code = payload.code,
                returnedState = payload.state,
                errorCode = payload.errorCode,
                grantedScopes = payload.grantedScopes,
                redirectUri = redirectUri,
            )
            when (result) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isLoading = false, infoMessage = "Akun TikTok terhubung.")
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.error.userMessage)
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            signOutAndRevokeUseCase()
            _uiState.update { it.copy(isLoading = false, infoMessage = "Berhasil keluar dari akun.") }
        }
    }

    fun requestDeleteAccountDialog(show: Boolean) {
        _uiState.update { it.copy(showDeleteDialog = show) }
    }

    fun confirmDeleteAccount() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, showDeleteDialog = false, errorMessage = null) }
            when (val res = deleteAccountUseCase()) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isLoading = false, infoMessage = "Akun dan seluruh data lokal telah dihapus.")
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.error.userMessage)
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }
}
