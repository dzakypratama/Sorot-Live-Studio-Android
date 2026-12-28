package com.sorot.studio.core.domain.error

sealed interface AppError {
    val userMessage: String
    val recoverable: Boolean

    sealed interface AuthError : AppError {
        data object TikTokLoginCancelled : AuthError {
            override val userMessage: String = "Masuk dengan TikTok dibatalkan."
            override val recoverable: Boolean = true
        }

        data object InvalidOAuthState : AuthError {
            override val userMessage: String = "Verifikasi keamanan OAuth gagal. Silakan masuk ulang."
            override val recoverable: Boolean = true
        }

        data class ScopeDenied(val missingScopes: List<String>) : AuthError {
            override val userMessage: String = "Izin profil TikTok diperlukan untuk melanjutkan."
            override val recoverable: Boolean = true
        }

        data class TokenExchangeFailed(val detail: String) : AuthError {
            override val userMessage: String = "Gagal menukar token TikTok. Coba lagi sebentar."
            override val recoverable: Boolean = true
        }

        data object SessionExpired : AuthError {
            override val userMessage: String = "Sesi akun TikTok berakhir. Silakan masuk kembali."
            override val recoverable: Boolean = true
        }

        data class AccountDeletionFailed(val detail: String) : AuthError {
            override val userMessage: String = "Gagal menghapus data akun saat ini. Coba lagi."
            override val recoverable: Boolean = true
        }
    }

    sealed interface PermissionError : AppError {
        data object CameraDenied : PermissionError {
            override val userMessage: String = "Izin kamera diperlukan untuk menayangkan video."
            override val recoverable: Boolean = true
        }

        data object MicDenied : PermissionError {
            override val userMessage: String = "Izin mikrofon diperlukan agar suara Anda terdengar."
            override val recoverable: Boolean = true
        }

        data class PermanentlyDenied(val permissions: List<String>) : PermissionError {
            override val userMessage: String = "Izin ditolak permanen. Buka Pengaturan aplikasi untuk mengaktifkan."
            override val recoverable: Boolean = true
        }
    }

    sealed interface MediaError : AppError {
        data object CameraUnavailable : MediaError {
            override val userMessage: String = "Kamera tidak tersedia pada perangkat ini."
            override val recoverable: Boolean = false
        }

        data object CameraPreempted : MediaError {
            override val userMessage: String = "Kamera sedang dipakai aplikasi lain — siaran dijeda sementara."
            override val recoverable: Boolean = true
        }

        data class EncoderInitFailed(val detail: String) : MediaError {
            override val userMessage: String = "Encoder video gagal disiapkan. Menurunkan profil kualitas."
            override val recoverable: Boolean = true
        }

        data object AudioFocusLost : MediaError {
            override val userMessage: String = "Audio dijeda sementara karena panggilan atau aplikasi lain."
            override val recoverable: Boolean = true
        }

        data object ThermalCritical : MediaError {
            override val userMessage: String = "Suhu perangkat terlalu tinggi. Siaran dihentikan demi keamanan."
            override val recoverable: Boolean = false
        }
    }

    sealed interface NetworkError : AppError {
        data object NoConnection : NetworkError {
            override val userMessage: String = "Tidak ada koneksi internet. Periksa Wi-Fi atau data seluler."
            override val recoverable: Boolean = true
        }

        data class InvalidRtmpUrl(val reason: String) : NetworkError {
            override val userMessage: String = reason
            override val recoverable: Boolean = true
        }

        data object RtmpAuthFailed : NetworkError {
            override val userMessage: String = "Stream Key TikTok tidak valid atau sudah kedaluwarsa. Perbarui kunci Anda."
            override val recoverable: Boolean = false
        }

        data class RtmpHandshakeFailed(val detail: String) : NetworkError {
            override val userMessage: String = "Gagal terhubung ke server RTMP/RTMPS TikTok."
            override val recoverable: Boolean = true
        }

        data object RtmpDropped : NetworkError {
            override val userMessage: String = "Koneksi siaran terputus. Mencoba menghubungkan ulang..."
            override val recoverable: Boolean = true
        }

        data object WebSocketDisconnected : NetworkError {
            override val userMessage: String = "Koneksi komentar terputus. Menyambung ulang..."
            override val recoverable: Boolean = true
        }

        data object ApiTimeout : NetworkError {
            override val userMessage: String = "Permintaan ke server melampaui batas waktu."
            override val recoverable: Boolean = true
        }
    }

    sealed interface PolicyError : AppError {
        data class ForbiddenWordsInTitle(val matchedWords: List<String>) : PolicyError {
            override val userMessage: String = "Judul siaran mengandung kata yang tidak diizinkan."
            override val recoverable: Boolean = true
        }

        data class AccountRestricted(val reason: String) : PolicyError {
            override val userMessage: String = "Akun sedang dibatasi: $reason"
            override val recoverable: Boolean = false
        }

        data class RemoteForceStopped(val reason: String, val appealUrl: String?) : PolicyError {
            override val userMessage: String = "Siaran dihentikan oleh moderasi: $reason"
            override val recoverable: Boolean = false
        }
    }
}
