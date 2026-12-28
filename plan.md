# Rencana Implementasi Rinci — **Sorot Studio** (Android Native Live Streaming ke TikTok LIVE)

Dokumen ini merupakan rencana kerja teknis menyeluruh untuk membangun aplikasi live streaming Android native **Sorot Studio** dengan **Kotlin** dan **Jetpack Compose**, setara secara fungsional dengan TikTok LIVE Studio, memiliki identitas visual dan ergonomi satu tangan yang khas, serta **mampu menyiarkan langsung ke TikTok LIVE**.

---

## 1. Lingkup, Asumsi, & Target Lingkungan

| Parameter | Nilai / Keputusan |
|---|---|
| Nama Aplikasi / Package | **Sorot Studio** (`com.sorot.studio`) |
| Bahasa & UI | Kotlin 2.1.x, Jetpack Compose (BOM 2025+), Material 3 |
| SDK | `minSdk = 26` (Android 8.0), `compileSdk = 35`, `targetSdk = 35` (Android 15) |
| Arsitektur ABI | `arm64-v8a`, `armeabi-v7a` |
| Pola Arsitektur | Clean Architecture + MVI / Unidirectional Data Flow (UDF), Multi-Module Gradle |
| Streaming & Kamera | **RootEncoder** (`com.github.pedroSG94.RootEncoder`) + Camera2 + OpenGL ES 3.0 + Hardware `MediaCodec` (H.264/AVC + AAC-LC) |
| Interaksi Real-Time | OkHttp 4 WebSocket (WSS) + Retrofit + Kotlinx Serialization |
| DI & Persistensi | Hilt (Dagger), Room (SQLite), DataStore, Android Keystore / Encrypted Vault |
| Target Perangkat | Dioptimalkan untuk kelas menengah (RAM 4–6 GB, Snapdragon 6xx/7xx / Helio G-series) hingga flagship |
| Autentikasi Akun | **Masuk / Daftar dengan Akun TikTok** via **TikTok Login Kit for Android** (OAuth 2.0 + PKCE resmi) + sesi terenkripsi per `open_id` (+ mode Demo Login khusus varian `debug`) |
| Mode Target Siaran | **TikTok LIVE Custom RTMP/RTMPS** (video & audio tampil langsung di akun TikTok kreator) + **Pluggable Interaction Bridge (WSS)** untuk komentar/hadiah + **Local Simulator** (varian `debug`) |

---

## 1.1 Integrasi Akun & Siaran Langsung ke TikTok LIVE (Arsitektur & Batasan Teknis)

Agar kreator dapat **daftar/masuk langsung menggunakan akun TikTok sendiri** sekaligus **menyiarkan video & audio langsung ke TikTok LIVE** secara aman dan patuh kebijakan Google Play maupun TikTok:

1. **Daftar / Masuk dengan Akun TikTok — TikTok Login Kit for Android (OAuth 2.0 + PKCE Resmi)**:
   - Aplikasi mengintegrasikan **TikTok Open SDK (`tiktok-open-sdk-auth`)** dengan alur **OAuth 2.0 + PKCE** (tidak ada form input kata sandi TikTok di dalam aplikasi — 100% aman dari kebijakan anti-phishing Google Play).
   - **Pengalaman Pengguna 1 Ketukan**:
     - Jika aplikasi TikTok terpasang di ponsel, login otomatis melompat ke aplikasi TikTok (*app-to-app handoff*) untuk persetujuan 1 ketukan; jika tidak terpasang, otomatis fallback ke *Chrome Custom Tabs* resmi TikTok.
     - Pengguna baru yang belum pernah terdaftar otomatis dibuatkan profil **Sorot Studio** berbasis `open_id` TikTok (sinkronisasi nama tampilan, `@username`, foto profil, status verifikasi, dan jumlah pengikut).
   - **Keamanan Kredensial (Production-Grade)**:
     - `Client Key` dikonfigurasi via `local.properties` / `BuildConfig`; **`Client Secret` tidak pernah disimpan di dalam APK** melainkan hanya berada di backend pertukaran token (`POST /v1/auth/tiktok/exchange`).
     - Aplikasi menghasilkan `code_verifier`, `code_challenge` (SHA-256 Base64URL), dan `state` acak per sesi login untuk mencegah serangan CSRF/intersepsi.
     - Token sesi (`accessToken`, `refreshToken`) dan profil tersimpan terenkripsi melalui **Android Keystore / Tink**, dilengkapi `OkHttp Authenticator` untuk *auto-refresh* token dan fitur **Keluar / Cabut Akses & Hapus Akun** (wajib untuk kebijakan *Account Deletion* Google Play).
   - **Scope OAuth yang Diminta**: `user.info.basic`, `user.info.profile`, dan `user.info.stats` (digunakan menampilkan profil kreator serta menginformasikan estimasi kelayakan LIVE).
   - **Batasan Penting TikTok Open API**: Scope publik TikTok Login Kit mengautentikasi identitas akun kreator, namun **tidak otomatis mengeluarkan Stream Key LIVE**. Oleh karena itu, setelah masuk dengan akun TikTok, kreator menautkan **Server URL & Stream Key TikTok LIVE** sekali saja (disimpan terenkripsi terikat ke `open_id` akun TikTok yang sedang login).

2. **Jalur Ingest Video & Audio — TikTok Custom RTMP/RTMPS (Resmi & Standar Industri)**:
   - Kreator yang memiliki akses **TikTok LIVE Custom RTMP / LIVE Studio** memperoleh **Server URL** (`rtmp://` atau `rtmps://`) dan **Stream Key** dari dasbor TikTok LIVE.
   - Aplikasi menyediakan lembar konfigurasi **Target Siaran: TikTok LIVE** untuk menempelkan Server URL & Stream Key (mendukung format gabungan maupun terpisah), dengan validasi skema URL otomatis, penyamaran (*masking*) karakter kunci, dan penyimpanan terenkripsi menggunakan **Android Keystore / EncryptedSharedPreferences** (kunci tidak pernah dicatat di Logcat atau Crashlytics).
   - **Tombol Uji Koneksi (*Preflight Handshake*)**: menguji jangkauan host RTMPS sebelum tombol Mulai Siaran ditekan.

3. **Profil Encoder Wajib Kompatibel TikTok LIVE (`TikTokLiveProfile`)**:
   - **Orientasi Default**: Potret `9:16` (`720x1280` default perangkat kelas menengah; `1080x1920` opsional) serta dukungan Lanskap `16:9` (`1280x720`).
   - **Video**: `H.264/AVC` (Main/Baseline), **Keyframe Interval (GOP) ketat 2 detik** (`iFrameInterval = 2`), `30 FPS` konstan, bitrate target `2.0 – 3.5 Mbps` (720p) atau `4.0 – 5.5 Mbps` (1080p) dengan *Adaptive Bitrate* (ABR) dalam batas aman ingest TikTok (`min 800 kbps`).
   - **Audio**: `AAC-LC`, sample rate `44.1 kHz` (atau `48 kHz`), bitrate `128 kbps`, Stereo/Mono.
   - **Protokol**: `RTMPS` (TLS) dan `RTMP` melalui **RootEncoder** (`RtmpCamera2`), dengan *auto-reconnect* otomatis ke URL ingest yang sama bila jaringan seluler sempat putus.

4. **Jalur Interaksi Real-Time (Komentar, Hadiah, Penonton, Moderasi) — `InteractionSource` Modular**:
   - TikTok tidak membuka API publik bebas untuk membaca komentar/hadiah atau mengeksekusi blokir/mute akun penonton dari aplikasi pihak ketiga tanpa integrasi mitra resmi.
   - Oleh karena itu, aplikasi memisahkan jalur video (RTMPS) dan jalur interaksi melalui kontrak `InteractionSource` dengan 3 mode yang dapat dipilih:
     - **Mode TikTok RTMP-Only (Standar)**: Video & audio live tampil langsung di TikTok LIVE melalui RTMPS; HUD aplikasi menampilkan telemetri encoder real-time (bitrate, FPS, durasi, sinyal), kontrol kamera/overlay 1-tangan, serta pintasan cepat membuka dasbor moderasi TikTok jika diperlukan.
     - **Mode Relay Bridge (WSS Terotorisasi)**: Menghubungkan panel komentar, notifikasi hadiah/follower/bergabung, dan daftar penonton ke endpoint WebSocket relay milik kreator/backend mitra yang dikonfigurasi di Pengaturan (tanpa menanamkan scraper tidak resmi di dalam APK sehingga aman dari penolakan Google Play).
     - **Mode Simulator (`debug`)**: Menyimulasikan trafik komentar, hadiah, dan penonton secara lokal untuk uji coba tampilan, layout overlay, dan stabilitas UI.
   - *Catatan Moderasi*: Pada mode RTMP-Only, filter kata terlarang dan moderasi bekerja pada lapisan HUD/overlay lokal; pada mode Relay/Partner API, perintah mute/blokir diteruskan ke endpoint backend yang dikonfigurasi.

---

## 2. Struktur Proyek & Modularisasi Gradle

```text
Project Tiktok Live Studio Android/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/
│   └── libs.versions.toml
├── build-logic/                          # Convention plugins (Android library, Compose, Hilt, Detekt)
├── app/                                  # Entry point, MainActivity, NavHost, Hilt Graph, Manifest
├── core/
│   ├── common/                           # Coroutine dispatchers, AppError, Result wrapper, formatters
│   ├── designsystem/                     # Tema Sorot Studio, warna, tipografi, komponen UI reusable
│   ├── domain/                           # Model domain, BroadcastStateMachine, UseCases, Repo interfaces
│   ├── database/                         # Room DB (riwayat siaran, kata terlarang, preset overlay) + DataStore + Encrypted Vault
│   ├── network/                          # Retrofit REST API, OkHttp WSS Client, InteractionSource Bridge, CommentBatchProcessor, Simulator
│   └── media-engine/                     # LiveStreamEngine, RootEncoder RTMPS adapter, ForegroundService, ABR, Thermal, GL Overlay
├── feature/
│   ├── auth/                             # Login/Daftar akun TikTok (TikTok Login Kit OAuth 2.0 + PKCE), callback URI, manajemen sesi & hapus akun
│   ├── onboarding/                       # Onboarding 1-tangan, izin kontekstual, kalibrasi jaringan
│   ├── studio-prelive/                   # Hub Studio, PreLiveStudioScreen, TikTokDestinationSheet, metadata, privasi, Photo Picker, VU meter
│   ├── broadcast/                        # LiveBroadcastScreen, kontrol 1-tangan, kualitas stream, editor overlay
│   ├── moderation/                       # AudienceModerationSheet, daftar penonton, filter kata, laporan UGC
│   └── analytics/                        # BroadcastSummaryScreen, AnalyticsHistoryScreen, Canvas line chart
└── docs/
    ├── architecture/                     # ADR-001 (Streaming & TikTok RTMPS), ADR-002 (Arsitektur & Service)
    ├── runbook-broadcast.md              # Triase error encoder/jaringan/TikTok ingest per chipset
    └── play-compliance-checklist.md      # Checklist kepatuhan UGC & Play Console
```

---

## 3. Rincian Implementasi Tiap Lapisan

### 3.1 `:core:designsystem` — Sistem Desain **Sorot Studio**
- **Palet Warna (`SorotColors.kt`)**:
  - `ObsidianSlate` (`#0E1116`), `GraphiteCard` (`#171C24`), `FrostedCharcoal` (`#B8141922`)
  - `AmberTerracotta` (`#FF6B35` — CTA & fokus primer), `IndigoPulse` (`#6366F1` — hadiah & VIP)
  - `SignalCrimson` (`#E53945` — lencana LIVE & error kritis), `MintSignal` (`#2ED4A7` — sehat), `WarmOchre` (`#F5A623` — peringatan)
  - `CloudWhite` (`#F5F7FA`), `MistGray` (`#9BA5B4`)
- **Tipografi (`SorotTypography.kt`)**:
  - `Plus Jakarta Sans` (Regular, Medium, SemiBold, Bold) untuk judul, label, komentar.
  - `IBM Plex Mono` (`fontFeatureSettings = "tnum"`) untuk timer durasi, bitrate, FPS, dan penghitung penonton.
- **Kebijakan Animasi (`LocalMotionPolicy`)**:
  - `MotionTier.FULL` (spring 0.78f/420f, micro-fade 180ms) dan `MotionTier.REDUCED` (otomatis aktif saat mode hemat baterai atau thermal >= MODERATE).
- **Komponen Inti**:
  - `GlassSurface`, `LiveStatusPill`, `ThumbControlButton`, `VerticalZoomRail`, `GradientFadeCommentBox`, `SorotModalBottomSheet` (tinggi maks 45% di mode live), `InteractionBannerPill` (hadiah/follower/bergabung).

### 3.2 `:core:domain` — Kontrak Bisnis & State Machine
- **Entitas Utama (`@Immutable`)**:
  - `TikTokUserProfile` (`openId`, `displayName`, `username`, `avatarUrl`, `isVerified`, `followerCount`, `followingCount`)
  - `AuthSession` (`user`, `accessToken`, `refreshToken`, `expiresAtEpochMs`, `authMode`: `TIKTOK_OAUTH | DEBUG_DEMO`)
  - `StreamDestination` (`TikTokCustomRtmp(serverUrl, streamKey, bridgeWssUrl?)`, `GenericRtmp(...)`, `LocalSimulator`)
  - `BroadcastConfig` (judul, kategori, thumbnailUri, privasi, ageRestricted18Plus, destination, streamProfile, overlayConfig)
  - `StreamQualityProfile` (resolusi termasuk preset `TikTok 720x1280` & `TikTok 1080x1920`, fps, `keyframeIntervalSec = 2`, targetBitrateKbps, minBitrateKbps, maxBitrateKbps, audioBitrateKbps, audioSampleRateHz = 44100, ecoMode)
  - `OverlayConfig` (layoutMode: `FULL | EDITORIAL_FRAME | SPLIT_INFO`, titleText, titleEnabled, titlePositionY, renderCommentsInVideo, watermarkUri, watermarkCorner, watermarkAlpha)
  - `LiveComment`, `InteractionEvent` (`Gift`, `NewFollower`, `ViewerJoined`), `ViewerMember`, `ModerationRule`, `BroadcastSummary`, `TelemetryPoint`
- **State Machine Deterministik (`BroadcastStateMachine.kt`)**:
  - State: `Idle -> Previewing -> Countdown(3..1) -> Connecting -> Live -> Reconnecting(attempt, max) -> Ended(summaryId)` + `FatalError(AppError)`.
  - Menolak transisi tidak sah dan menjamin pembersihan sumber daya saat transisi menuju `Ended` / `FatalError`.
- **Hierarki Error (`AppError.kt`)**:
  - `AuthError` (TikTokLoginCancelled, InvalidOAuthState, ScopeDenied, TokenExchangeFailed, SessionExpired, AccountDeletionFailed)
  - `PermissionError` (CameraDenied, MicDenied, PermanentlyDenied)
  - `MediaError` (CameraUnavailable, CameraPreempted, EncoderInitFailed, AudioFocusLost, ThermalCritical)
  - `NetworkError` (NoConnection, InvalidRtmpUrl, RtmpAuthFailed, RtmpHandshakeFailed, RtmpDropped, WebSocketDisconnected, ApiTimeout)
  - `PolicyError` (ForbiddenWordsInTitle, AccountRestricted, RemoteForceStopped)
- **Use Cases**:
  - `SignInWithTikTokUseCase`, `HandleTikTokAuthCallbackUseCase`, `RefreshSessionUseCase`, `SignOutAndRevokeUseCase`, `DeleteAccountUseCase`, `ValidateTikTokRtmpCredentialsUseCase`, `ValidatePreLiveConfigUseCase`, `RecommendStreamQualityUseCase`, `CalculateHourlyDataUsageUseCase`, `FilterCommentUseCase`, `StartBroadcastUseCase`, `EndBroadcastUseCase`, `ModerateViewerUseCase`, `BuildLocalSummaryUseCase`.

### 3.3 `:core:media-engine` — Kamera, GLES Overlay, Encoding, & Foreground Service
- **Abstraksi `LiveStreamEngine`**:
  - Metode: `attachPreview(surface)`, `detachPreview()`, `startPreview()`, `stopPreview()`, `switchCamera()`, `setZoomRatio(Float)`, `setFlashEnabled(Boolean)`, `focusAt(x, y)`, `setMicMuted(Boolean)`, `updateBitrate(Int)`, `updateOverlay(OverlayConfig)`, `testConnection(rtmpsUrl)`, `startStream(rtmpsUrl, profile)`, `stopStream()`.
  - Flow observasi: `engineState`, `telemetryFlow` (fps, bitrate aktual, droppedFrames, audioLevelDb), `errorFlow`.
- **Implementasi Produksi (`RootEncoderStreamEngine.kt`)**:
  - Menggunakan `RtmpCamera2` dari RootEncoder dengan `OpenGlView` agar pratinjau layar dan output video yang masuk ke TikTok LIVE identik (WYSIWYG).
  - *TikTok Ingest URL Builder*: menggabungkan `serverUrl` + `streamKey` dengan aman (menangani trailing slash & query param token TikTok).
  - *Hardware Codec Probing* (`CodecCapabilityProbe.kt`): memeriksa `MediaCodecList` untuk menentukan profil H.264 aman (`Main` -> fallback `Baseline`), mengunci `iFrameInterval = 2` sesuai spesifikasi ingest TikTok, dan menentukan resolusi maksimum perangkat.
  - *GL Overlay Compositor* (`GlOverlayManager.kt`): mengelola filter teks judul, bingkai layout, dan bitmap watermark (di-resize aman maks 512px & dibersihkan saat selesai).
- **Adaptasi Performa & Termal**:
  - `AbrController.kt`: memantau rasio *dropped frames* dan antrian paket tiap 2 detik; menurunkan bitrate bertahap hingga `minBitrateKbps` saat macet, dan menaikkan perlahan saat stabil 15 detik berturut-turut.
  - `ThermalMonitor.kt`: memanfaatkan `PowerManager.addThermalStatusListener` (API 29+); memicu penurunan bitrate 20% pada `MODERATE` dan fallback `540p@24fps` + `MotionTier.REDUCED` pada `SEVERE`.
- **Siklus Hidup Layanan (`BroadcastForegroundService.kt`)**:
  - Deklarasi `android:foregroundServiceType="camera|microphone"` di `AndroidManifest.xml`.
  - Notifikasi persisten menampilkan status `LIVE • TikTok`, durasi, dan aksi cepat `Akhiri Siaran`.
  - Mendengarkan `AudioManager.OnAudioFocusChangeListener` (jeda audio/frame saat panggilan masuk, pulih otomatis saat panggilan selesai).
- **Implementasi Pengujian (`FakeLiveStreamEngine.kt`)**:
  - Memungkinkan pengembangan UI penuh dan pengujian otomatis tanpa kamera/server RTMP fisik.

### 3.4 `:core:network` & `:core:database`
- **REST API (`SorotApiService.kt`) & Pluggable `InteractionSource`**:
  - `InteractionSource` mendukung 3 implementasi: `RtmpOnlyInteractionSource` (tanpa socket eksternal, fokus telemetri), `WebSocketBridgeInteractionSource` (terhubung ke endpoint WSS relay kreator/mitra), dan `SimulatorInteractionSource` (pengujian debug).
  - OkHttp WebSocket dengan *heartbeat* ping/pong setiap 15 detik, *exponential backoff* + jitter (1s, 2s, 4s, 8s, 15s), dan penanganan pesan sistem `FORCE_STOP_BY_MODERATION`.
  - **`CommentBatchProcessor.kt`**: menggabungkan pesan masuk dalam jendela 200ms agar UI Compose tidak recompose berlebihan saat trafik tinggi, menerapkan `FilterCommentUseCase`, membatasi buffer lokal maksimal **200 komentar**, dan menggabungkan (*coalesce*) notifikasi penonton bergabung yang datang serentak.
- **Database Lokal (`SorotDatabase.kt` — Room + DataStore + Encrypted Vault)**:
  - Tabel: `broadcast_history`, `telemetry_snapshots` (untuk pemulihan jika crash saat live), `blocked_keywords`, `saved_overlay_presets`.
  - **Encrypted Key Vault (`SecureCredentialStore.kt`)**: menyimpan sesi OAuth TikTok (`accessToken`, `refreshToken`, `open_id`) serta `TikTok Server URL`, `Stream Key`, dan opsional `Bridge WSS URL` (terisolasi per `open_id` akun) terenkripsi via Android Keystore / Tink Crypto.
  - Preferences DataStore: status onboarding, preferensi kualitas stream, preferensi privasi default, persetujuan Pedoman Komunitas & verifikasi usia 18+.

### 3.5 Modul Fitur (`:feature:*`)

| Modul | Layar & Komponen Utama | Fokus UX & Keandalan |
|---|---|---|
| `:feature:auth` | `TikTokAuthScreen`, `TikTokCallbackActivity`, `AccountSettingsSection`, `DeleteAccountDialog` | Tombol utama **Lanjutkan dengan TikTok** (OAuth 2.0 + PKCE via TikTok Login Kit dengan fallback Chrome Custom Tabs), penanganan pengguna baru otomatis (daftar + masuk dalam 1 alur), persetujuan Syarat & Usia 18+, mode Demo Login di `debug`, serta fitur Keluar & Hapus Akun di Profil. |
| `:feature:onboarding` | `OnboardingScreen`, `PermissionRationaleSheet`, `NetworkProbeCard` | Permintaan izin *Just-in-Time* (Kamera, Mikrofon, Notifikasi), penanganan *permanent denial* ke Settings, rekomendasi kualitas awal. |
| `:feature:studio-prelive` | `StudioHubScreen`, `PreLiveStudioScreen`, `TikTokDestinationSheet`, `CountdownOverlay` | Navigasi 3 tab di hub; kanvas kamera penuh di Pre-Live; pengaturan **Tujuan TikTok LIVE** (input/tempel Server URL & Stream Key terenkripsi, panduan singkat ambil kunci dari TikTok, tes koneksi RTMPS, opsi URL Bridge WSS); input judul/kategori/privasi; Photo Picker; VU meter mikrofon; hitung mundur 3-2-1. |
| `:feature:broadcast` | `LiveBroadcastScreen`, `StreamQualitySheet`, `OverlayEditorSheet`, `EndBroadcastDialog` | 70% area atas bebas tombol; kontrol 1-tangan (Flip, Flash, Mic, Zoom rail kanan); panel komentar gradasi kiri bawah dengan *pin* & tombol "Komentar baru ↓"; jalur notifikasi hadiah/follower/bergabung; `BackHandler` mencegah keluar tidak sengaja; peringatan jaringan seluler & estimasi GB/jam. |
| `:feature:moderation` | `AudienceModerationSheet` (Tab Penonton, Moderator/Blokir, Privasi & Filter), `ReportContentDialog` | Aksi cepat 2 ketukan dari komentar atau daftar penonton; *optimistic UI update* dengan rollback jika gagal; mode lambat (*slow mode*), pengikut saja, filter kata lokal+server, pelaporan UGC sesuai kebijakan Google Play. |
| `:feature:analytics` | `BroadcastSummaryScreen`, `AnalyticsHistoryScreen`, `ViewerCurveChart` | KPI grid monospaced (penonton unik, puncak, durasi, follower baru, hadiah); grafik garis Canvas kustom ringan; ringkasan kesehatan bitrate/FPS; fallback ke data lokal Room bila sinkronisasi server tertunda. |

---

## 4. Matriks Penanganan Error Produksi

| Skenario Error | Mekanisme Deteksi | Aksi Pemulihan Otomatis | Respons UI ke Kreator |
|---|---|---|---|
| Pengguna membatalkan login TikTok / menolak scope | Callback `AuthResponse` (`errorCode`) | Bersihkan `code_verifier` & `state` sementara | Pesan halus "Masuk dengan TikTok dibatalkan" + tombol coba lagi |
| `state` OAuth tidak cocok / token exchange gagal | Validasi `HandleTikTokAuthCallbackUseCase` | Tolak sesi, jangan simpan token | Pesan "Verifikasi keamanan gagal, silakan masuk ulang" |
| Token sesi kedaluwarsa (HTTP 401) | `OkHttp Authenticator` | Refresh token otomatis 1x; jika gagal, logout bersih | Arahkan ke `TikTokAuthScreen` dengan info "Sesi berakhir" |
| Izin kamera/mikrofon dicabut saat aplikasi di background | Re-check pada `ON_RESUME` | Hentikan pratinjau aman tanpa crash | Kartu rationale + tombol "Buka Pengaturan" |
| Format Server URL / Stream Key TikTok tidak valid | `ValidateTikTokRtmpCredentialsUseCase` | Cegah start stream sebelum URL valid | Validasi inline di `TikTokDestinationSheet` |
| Koneksi RTMPS TikTok ditolak / Stream Key kedaluwarsa | Callback `onAuthError` / error handshake | Hentikan loop retry (tidak spam ingest TikTok) | Dialog "Stream Key TikTok tidak valid/kedaluwarsa" + tombol "Perbarui Kunci" |
| Kegagalan inisialisasi `MediaCodec` (profil tidak didukung) | Exception pada `prepareVideo` | Fallback bertahap: H.264 Main -> Baseline -> 720p -> 540p | Toast teknis singkat jika profil diturunkan |
| Kamera diambil alih aplikasi lain / panggilan telepon | `CameraDevice.onError` / `AudioFocusLoss` | Pertahankan koneksi RTMPS dengan frame jeda + audio hening | Banner "Kamera/Audio Dijeda Sementara" |
| Koneksi RTMPS terputus (jaringan seluler fluktuatif) | Callback `onDisconnect` | Auto-reconnect 5x dengan backoff (2s–15s) ke URL yang sama | Banner atas non-blokir "Menghubungkan ulang (x/5)..." + tombol Akhiri |
| WebSocket Bridge komentar terputus | `WebSocketListener.onFailure` | Auto-reconnect independen dari jalur video RTMPS | Pil kecil di panel komentar "Menyambung komentar..." |
| Suhu perangkat tinggi (`THERMAL_STATUS_SEVERE`) | `PowerManager.ThermalStatusListener` | Turunkan resolusi ke 540p@24fps + aktifkan `MotionTier.REDUCED` | Toast halus "Perangkat hangat — mode stabil aktif" |
| Sesi dihentikan moderator platform (UGC) | Event WSS `FORCE_STOP_BY_MODERATION` | Hentikan encoder & layanan segera | Layar pemberitahuan kebijakan + tautan banding |
| Aplikasi crash/tertutup saat live | Snapshot berkala di Room setiap 30 detik | Saat dibuka ulang, tawarkan lihat ringkasan parsial | Kartu "Sesi sebelumnya terhenti — lihat ringkasan" |

---

## 5. Rencana Pengujian Menyeluruh (*Production-Ready*)

1. **Unit Tests (JUnit 5 + MockK + Turbine + Coroutines Test)** — target cakupan >= 80% pada logika inti:
   - `PkceAndTikTokAuthTest`: pembuatan `code_verifier`/`code_challenge` RFC 7636, validasi kecocokan `state`, penanganan pembatalan & error token exchange, serta *auto-refresh* token.
   - `TikTokRtmpUrlValidatorTest`: parsing Server URL + Stream Key (terpisah/gabungan, `rtmp://` & `rtmps://`, query token, pencegahan leak saat `toString()`).
   - `BroadcastStateMachineTest`: seluruh transisi valid, penolakan transisi ilegal, error autentikasi vs reconnect jaringan.
   - `AbrControllerTest`: reaksi kenaikan/penurunan bitrate pada simulasi *packet loss* & *dropped frames*.
   - `CommentBatchProcessorTest`: uji beban 100 komentar/detik (verifikasi batching 200ms & batas maksimal 200 item).
   - `FilterCommentUseCaseTest`: normalisasi spasi, huruf besar/kecil, variasi tanda baca pada kata terlarang.
   - `QualityAndDataCalculatorTest`: estimasi MB/GB per jam dan verifikasi preset TikTok (`720x1280`, GOP 2s, AAC 44.1kHz).
   - `ViewModelTests`: `PreLiveViewModel`, `BroadcastViewModel`, `ModerationViewModel` (termasuk *optimistic rollback*), `AnalyticsViewModel`.
2. **UI & Instrumentation Tests (Compose UI Test + Hilt Testing + Robolectric)**:
   - Alur onboarding & izin ditolak/diterima/ditolak permanen.
   - Input & masking Stream Key TikTok pada `TikTokDestinationSheet`.
   - Interaksi 1-tangan di `LiveBroadcastScreen`: tap komentar -> pin/mute/blokir, tombol *scroll-to-bottom*, cegatan tombol Back, dialog konfirmasi Akhiri.
   - Validasi batas tinggi *bottom sheet* (<= 45% tinggi layar) agar wajah pada kanvas video tidak tertutup.
   - Uji `RoomDatabase` migrasi dan pemulihan snapshot analitik.
3. **Performance, Thermal, & Chaos Verification**:
   - `Macrobenchmark` (startup time & frame timing panel komentar saat trafik tinggi).
   - Integrasi `LeakCanary` pada build `debug` untuk mendeteksi kebocoran `Surface`, `GLContext`, dan `BroadcastForegroundService`.
   - Skenario uji lapangan manual (*Checklist QA*): siaran 60 menit non-stop ke TikTok Custom RTMP (atau server RTMP staging SRS) pada perangkat kelas menengah RAM 4 GB + perpindahan Wi-Fi <-> 4G/5G + panggilan telepon masuk.

---

## 6. Urutan Eksekusi Bertahap (Milestone Implementasi)

| Milestone | Fokus Pekerjaan | Deliverable Utama & Kriteria Selesai (*Definition of Done*) |
|---|---|---|
| **M0 — Fondasi & Build** | Setup proyek Gradle multi-modul, `libs.versions.toml`, convention plugins, Detekt/Ktlint, Hilt, Manifest izin dasar. | `./gradlew assembleDebug` hijau; seluruh modul terhubung rapi. |
| **M1 — Sistem Desain** | Implementasi `:core:designsystem` (tema *Sorot Studio*, warna, tipografi, komponen HUD 1-tangan, motion policy). | Preview Compose lengkap & Compose UI test komponen inti lulus. |
| **M2 — Domain & State Machine** | Implementasi `:core:domain` (entitas, `StreamDestination`, validator TikTok RTMP, `BroadcastStateMachine`, `AppError`, seluruh UseCases, kontrak repository). | 100% unit test state machine, validator URL TikTok, & use case lulus. |
| **M3 — Database, Vault, & Network** | Implementasi `:core:database` (Room + DataStore + `StreamCredentialStore` terenkripsi) dan `:core:network` (Retrofit, OkHttp WSS, `InteractionSource` 3 mode, `CommentBatchProcessor`). | Unit test DAO, enkripsi kredensial, WebSocket reconnect, & load-test batching komentar lulus. |
| **M4 — Media Engine & Service** | Implementasi `:core:media-engine` (`LiveStreamEngine`, `RootEncoderStreamEngine` RTMPS TikTok-compliant, `FakeLiveStreamEngine`, `BroadcastForegroundService`, `AbrController`, `ThermalMonitor`, `GlOverlayManager`). | Build sukses dengan RootEncoder; preset 9:16 GOP 2s terverifikasi; unit test ABR & thermal lulus. |
| **M5 — Fitur Auth TikTok, Onboarding, & Pre-Live** | Implementasi `:feature:auth` (TikTok Login Kit OAuth 2.0 + PKCE, callback, sesi terenkripsi, hapus akun), `:feature:onboarding`, dan `:feature:studio-prelive` (Hub Studio, Pre-Live, `TikTokDestinationSheet`, Photo Picker, VU meter, countdown). | Alur end-to-end dari Masuk dengan Akun TikTok -> izin -> tempel Stream Key TikTok -> tes koneksi -> mulai siaran berfungsi penuh + unit & UI test lulus. |
| **M6 — Fitur Broadcast, Overlay, Moderasi, & Analitik** | Implementasi `:feature:broadcast`, `:feature:moderation`, `:feature:analytics`, serta integrasi penuh navigasi di `:app`. | Seluruh fitur utama aktif, termasuk push RTMPS ke TikTok LIVE, overlay WYSIWYG, komentar real-time, notifikasi hadiah/follower, moderasi, dan ringkasan grafik Canvas + UI test lulus. |
| **M7 — Hardening, Dokumentasi, & Kepatuhan Play** | Audit ProGuard/R8 release, LeakCanary check, verifikasi performa mid-range, penyusunan `README.md`, ADR, Runbook, & Play Compliance Checklist. | `./gradlew testDebugUnitTest lintDebug assembleRelease` hijau tanpa error; seluruh dokumentasi lengkap. |

---

## 7. Keputusan yang Perlu Disetujui Sebelum Eksekusi

1. **Lingkup Build**: Eksekusi bertahap **M0 → M7** di direktori proyek ini dengan:
   - **Daftar / Masuk via Akun TikTok sendiri** menggunakan **TikTok Login Kit for Android (OAuth 2.0 + PKCE resmi)** + penyimpanan sesi terenkripsi (+ tombol *Demo Akun TikTok* khusus varian `debug` agar bisa diuji sebelum mendaftarkan `Client Key` di TikTok Developer Portal).
   - **Siaran langsung nyata ke TikTok LIVE via Custom RTMP/RTMPS** (preset potret `9:16` H.264 GOP 2 detik + AAC 44.1 kHz + penyimpanan Stream Key terenkripsi per `open_id`).
   - **Pluggable WSS Bridge** untuk komentar/hadiah real-time serta **Mode Simulator** di build `debug`.
2. **Konfirmasi Target**: Apakah rencana di atas sudah final dan siap mulai kita bangun dari Milestone M0?
