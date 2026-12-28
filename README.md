<div align="center">

<img src="core/designsystem/src/main/res/drawable-nodpi/ic_brand_logo.png" width="96" height="96" alt="Sorot Studio Logo" />

# 🎬 Sorot Studio — TikTok LIVE Studio for Android

**Studio Live Streaming Android Native bergaya 100% TikTok LIVE Studio — 5-Zona Interaktif, RTMP/RTMPS 9:16 Stabil, OAuth 2.0 + PKCE.**

[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Architecture](https://img.shields.io/badge/Architecture-Clean%20%2B%20MVI%20(13%20Modules)-FE2C55)](#arsitektur--modularisasi)
[![Release APK](https://img.shields.io/badge/Release%20APK-v1.0.0%20Ready-25F4EE)](../../releases)

*Dibangun sepenuhnya dengan **Kotlin**, **Jetpack Compose**, **OpenGL ES 3.0**, **Hardware MediaCodec (H.264/AAC-LC)**, dan **RootEncoder** — menghadirkan pengalaman penuh **TikTok LIVE Studio** (5-zona workspace, 8-handle interactive canvas, audio mixer 3-kanal + VU meter, split-panel Rank/Gift & LIVE Chat) langsung di perangkat Android.*

</div>

---

## ✨ Mengapa Sorot Studio?

Kreator LIVE sering kesulitan mengoperasikan aplikasi streaming yang penuh tombol kecil di layar saat sedang merekam sendiri. **Sorot Studio** dirancang khusus untuk **kendali satu tangan** di lapangan dengan tetap memenuhi spesifikasi ketat **TikTok LIVE Custom RTMP/RTMPS**:

- 🔐 **Login 1 Ketukan dengan Akun TikTok (OAuth 2.0 + PKCE Resmi)**
  - Menggunakan **TikTok Login Kit for Android** dengan *app-to-app handoff* ke aplikasi TikTok dan fallback otomatis ke *Chrome Custom Tabs*.
  - Tanpa form kata sandi TikTok di dalam aplikasi & tanpa `Client Secret` di dalam APK.
  - Token OAuth & Stream Key disimpan terenkripsi per `open_id` melalui **Google Tink (`AES256_GCM`) + Android Keystore**.
- 📡 **Siaran Langsung ke TikTok LIVE (Custom RTMP / RTMPS)**
  - Preset potret **9:16** (`720x1280 @ 30 FPS` default & `1080x1920 @ 30 FPS` HD) + lanskap `16:9` (`1280x720`) & mode hemat `540p @ 24 FPS`.
  - **Keyframe Interval (GOP) ketat 2 detik**, audio **AAC-LC 44.1 kHz / 128 kbps**, tombol **Uji Koneksi (Preflight Handshake)**, serta *auto-reconnect* otomatis 5x saat jaringan seluler fluktuatif.
- 🎛️ **Antarmuka Lengkap Bergaya TikTok LIVE Studio (5 Panel Utama)**
  - **Panel Adegan & Sumber (*Scenes & Sources*)**: Buat multi-adegan dengan transisi mulus (`Fade`, `Geser`, `Potong`), tambahkan hingga **20 sumber per adegan** (Kamera, Tangkap Layar, Teks, Logo, Widget Target LIVE, Kotak Chat, Bingkai), atur urutan layer/kunci/visibilitas, serta pilih **Potret 9:16**, **Lanskap 16:9**, atau **Tata Letak Ganda (*Dual Layout*)**.
  - **Canvas Pratinjau & Mobile View**: Seret posisi & ubah ukuran elemen langsung di kanvas, sunting **Info LIVE** (Topik, Deskripsi, Kategori, Sampul), dan aktifkan **Pratinjau Seluler (*Mobile View*)** untuk memeriksa zona aman tampilan penonton di HP (otomatis nonaktif di Mode Director atau Tata Letak Ganda).
  - **Audio Mixer & Efek Suara**: Kontrol volume & mute terpisah untuk **Mikrofon**, **Speaker/Sistem**, dan **Media/Musik** lengkap dengan meter level real-time, *Noise Suppression*, serta 6 tombol **Soundboard Efek Suara**.
  - **Panel Chat, Gift & Interaksi**: Pantau komentar real-time, notifikasi Gift, manajemen **Co-Hosting / Multi-Guest**, papan **Ranking Top Gifter**, dan **Alat Monetisasi** (Target LIVE).
  - **Monitor Performa & Rekaman**: Pantau **CPU %**, **RAM**, **Bitrate & RTT Jaringan**, **Frame Drop**, dan **FPS** secara langsung, ditambah tombol **Rekam Lokal (REC)** serta **Sorot Momen Terbaik (*Highlight Clip*)**.
- 🛡️ **Adaptor Performa, Termal, & Moderasi Real-Time**
  - **Adaptive Bitrate (ABR)** & **Thermal Monitor** otomatis menurunkan bitrate / beralih ke `MotionTier.REDUCED` saat suhu perangkat naik.
  - **Pluggable `InteractionSource`**: pilih mode **RTMP-Only**, **WebSocket Relay Bridge (WSS)**, atau **Simulator Lokal (Debug)** lengkap dengan *200ms comment batching* (buffer maks 200), sematkan komentar, bisukan/blokir penonton, filter kata terlarang, dan pelaporan UGC.
- 📊 **Analitik Pasca-Siaran & Pemulihan Crash**
  - Ringkasan KPI tabular monospaced, grafik kurva penonton `Canvas` ringan, riwayat lokal Room, dan *snapshot* telemetri setiap 30 detik untuk pemulihan parsial bila siaran terhenti mendadak.

---

## 🏗️ Arsitektur & Modularisasi

Proyek ini memakai **Clean Architecture + MVI / Unidirectional Data Flow** yang terpecah menjadi **13 modul Gradle** bersih tanpa ketergantungan sirkular:

```text
SorotStudio/
├── app/                      # MainActivity, 3-Tab Studio Hub, NavHost, Hilt, R8/ProGuard, LeakCanary
├── build-logic/              # Convention plugins (Android App/Library, Compose, Hilt, Kotlin JVM)
├── core/
│   ├── common/               # Pure JVM: AppResult, DispatcherProvider, TimeProvider, Formatters
│   ├── domain/               # Pure JVM: Models, BroadcastStateMachine, AppError, UseCases, Contracts
│   ├── designsystem/         # Tema Sorot Studio, GlassSurface, LiveStatusPill, VerticalZoomRail, MotionPolicy
│   ├── database/             # Room DB, DataStore, Encrypted Vault (Google Tink + Android Keystore)
│   ├── network/              # Retrofit API, OkHttp Auto-Refresh 401, InteractionSource (3 mode), BatchProcessor
│   └── media-engine/         # RootEncoder RTMPS Engine, CodecProbe, ABR, ThermalMonitor, GL Overlay, ForegroundService
├── feature/
│   ├── auth/                 # TikTok Login Kit OAuth 2.0 + PKCE, Callback URI, Hapus Akun, Demo Login (debug)
│   ├── onboarding/           # Izin kontekstual Just-in-Time & Kalibrasi jaringan awal
│   ├── studio-prelive/       # Pre-Live Camera, TikTokDestinationSheet, Photo Picker, VU Meter, Countdown 3-2-1
│   ├── broadcast/            # Live HUD 1-Tangan, Zoom Rail, Komentar Gradasi, Overlay & Kualitas Live
│   ├── moderation/           # Sheet Moderasi (<= 45% layar), Filter Kata, Mode Lambat, Pelaporan UGC
│   └── analytics/            # Ringkasan KPI, Kurva Penonton Canvas, Riwayat Lokal Room
└── docs/                     # ADR-001, ADR-002, Runbook Triase Chipset, Checklist Kepatuhan Play
```

---

## 🚀 Unduh & Build Release

### Opsi 1 — Unduh APK Release Siap Pasang
Buka halaman **[Releases](../../releases)** di repositori ini untuk mengunduh berkas **`SorotStudio-v1.0.0-release.apk`** yang sudah terkompilasi penuh dengan optimasi **R8/ProGuard** dan dukungan ABI `arm64-v8a` + `armeabi-v7a`.

### Opsi 2 — Build dari Kode Sumber

1. **Prasyarat**: JDK 17+, Android SDK (`compileSdk = 35`, `build-tools 35.0.0`).
2. **Konfigurasi `local.properties`** di root proyek:
   ```properties
   sdk.dir=/path/to/android-sdk
   tiktok.client.key=YOUR_TIKTOK_CLIENT_KEY
   tiktok.redirect.uri=sorotstudio://auth/tiktok/callback
   sorot.api.base.url=https://api.sorot.studio/
   ```
   > ⚠️ `Client Secret` **tidak pernah** ditanam di dalam APK. Pertukaran kode OAuth dilakukan di backend (`POST /v1/auth/tiktok/exchange`).
3. **Jalankan Pengujian & Build**:
   ```bash
   # Jalankan seluruh unit test (JUnit 5 JVM + Robolectric + ViewModel tests)
   ./gradlew :core:common:test :core:domain:test testDebugUnitTest

   # Build APK Debug (dengan LeakCanary & Mode Demo/Simulator)
   ./gradlew assembleDebug

   # Build APK Release (R8 minification + resource shrinking)
   ./gradlew assembleRelease

   # Verifikasi Android Lint seluruh modul
   ./gradlew lintDebug
   ```

---

## 📚 Dokumentasi Teknis

- 📘 [ADR-001 — Jalur Streaming TikTok LIVE (Custom RTMPS) & Pemisahan Interaksi](docs/architecture/ADR-001.md)
- 📗 [ADR-002 — Arsitektur Multi-Modul & Siklus Hidup Foreground Service](docs/architecture/ADR-002.md)
- 🛠️ [Runbook Triase Siaran, Encoder & Chipset Mid-Range](docs/runbook-broadcast.md)
- ✅ [Checklist Kepatuhan Google Play & Kebijakan UGC](docs/play-compliance-checklist.md)
