# Runbook Triase Siaran — Sorot Studio

Panduan penanganan masalah produksi pada encoder `MediaCodec`, jaringan RTMP/RTMPS TikTok, dan manajemen termal perangkat kelas menengah (RAM 4–6 GB).

## 1. Error Ingest TikTok RTMP/RTMPS

| Gejala / Error | Penyebab Umum | Tindakan Pemulihan |
|---|---|---|
| `RtmpAuthFailed` (HTTP 403 / Auth ditolak) | Stream Key TikTok kedaluwarsa (kunci TikTok sering berganti per sesi) atau salah salin | Aplikasi langsung berhenti retry agar tidak memicu rate-limit. Minta kreator menyalin ulang Stream Key di `TikTokDestinationSheet`. |
| `RtmpHandshakeFailed` | Port 443/1935 diblokir firewall Wi-Fi kantor/publik atau DNS gagal | Gunakan tombol **Uji Koneksi** pada `TikTokDestinationSheet`, lalu pindah ke jaringan seluler 4G/5G jika Wi-Fi memblokir port RTMP. |
| `RtmpDropped` berulang saat live | Jaringan seluler fluktuatif / pindah sel | `BroadcastViewModel` menjalankan auto-reconnect 5x dengan backoff (2s–15s). Jika seluruh 5 percobaan gagal, turunkan preset ke `540p @ 24 FPS` (`EcoPortrait540p`). |

## 2. Triase Encoder & Chipset Android

- **MediaTek Helio G-series / Exynos kelas menengah**:
  - Jika `prepareVideo` gagal dengan profil H.264 Main pada `1080x1920`, `RootEncoderStreamEngine` otomatis fallback ke `720x1280` lalu `540x960` Baseline.
  - Pastikan GOP tetap terkunci pada `2 detik` (`keyframeIntervalSec = 2`) agar pemutar HLS/FLV TikTok tidak buffering.
- **Termal Perangkat (`PowerManager.ThermalStatusListener`)**:
  - `MODERATE`: `AbrController` memangkas target bitrate 20% dan UI mengaktifkan `MotionTier.REDUCED`.
  - `SEVERE`: Turunkan ke profil hemat `540p @ 24 FPS` dan tampilkan banner stabilitas.
  - `CRITICAL`: Hentikan encoder segera dan simpan ringkasan analitik lokal.

## 3. Pemulihan Pasca Crash & Interupsi

- **Panggilan Telepon Masuk**: `BroadcastForegroundService` menerima `AUDIOFOCUS_LOSS_TRANSIENT`, mematikan input mikrofon sementara (`pauseForPreemption`), dan memulihkan audio otomatis saat panggilan selesai.
- **Aplikasi Tertutup Paksa**: `telemetry_snapshots` tersimpan di Room setiap 30 detik. Saat dibuka ulang, `PreLiveStudioScreen` menampilkan kartu pemulihan untuk melihat ringkasan parsial.

## 4. Checklist QA Lapangan (Perangkat RAM 4 GB)

- [ ] Siaran 60 menit non-stop ke endpoint RTMP/RTMPS staging (atau TikTok Custom RTMP) pada preset `720x1280 @ 30 FPS`.
- [ ] Uji perpindahan Wi-Fi <-> 4G/5G saat live dan pastikan auto-reconnect memulihkan stream.
- [ ] Uji panggilan telepon masuk + kembali ke aplikasi tanpa freeze pratinjau GL.
- [ ] Periksa laporan `LeakCanary` pada build `debug` untuk memastikan nol kebocoran `OpenGlView` dan `BroadcastForegroundService`.
