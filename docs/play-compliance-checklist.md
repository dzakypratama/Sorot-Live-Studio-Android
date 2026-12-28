# Checklist Kepatuhan Google Play & Kebijakan UGC — Sorot Studio

## 1. Keamanan Autentikasi & Data Akun
- [x] **Tanpa Phishing Kredensial**: Login menggunakan TikTok Login Kit (OAuth 2.0 + PKCE resmi) dengan *app-to-app handoff* / Chrome Custom Tabs — tidak ada form input password TikTok di dalam APK.
- [x] **Tanpa Client Secret di APK**: `Client Secret` tidak ditanam di `BuildConfig` maupun aset; token exchange berada di backend server.
- [x] **Enkripsi Data Sensitif**: Token OAuth dan Stream Key TikTok LIVE disimpan terenkripsi dengan Google Tink (`AES256_GCM`) + Android Keystore; `toString()` menyamarkan kunci; log debug dilucuti oleh R8 pada build release.
- [x] **Hapus Akun (Account Deletion Policy)**: Tersedia alur **Keluar** dan **Hapus Akun Permanen** (`DeleteAccountDialog`) pada tab Akun yang mencabut sesi serta menghapus seluruh kredensial & riwayat lokal.
- [x] **Backup Dinonaktifkan**: `android:allowBackup="false"` di `AndroidManifest.xml` untuk mencegah kebocoran file database/vault melalui ADB backup.

## 2. Kepatuhan User-Generated Content (UGC)
- [x] **Persetujuan Pedoman Komunitas & Verifikasi Usia 18+**: Wajib dicentang sebelum masuk di `TikTokAuthScreen` dan tersimpan di DataStore.
- [x] **Moderasi Aktif**: Kreator dapat menyematkan komentar, membisukan, memblokir penonton, mengaktifkan mode lambat/pengikut saja, dan memfilter kata terlarang secara lokal maupun server.
- [x] **Pelaporan Konten (In-App Reporting)**: `ReportContentDialog` tersedia langsung dari daftar penonton untuk melaporkan pelecehan, spam, konten tidak pantas, atau penyamaran identitas.
- [x] **Remote Force Stop**: Penanganan event `FORCE_STOP_BY_MODERATION` segera menghentikan siaran dan menampilkan pemberitahuan kebijakan serta jalur banding.

## 3. Izin Android & Foreground Service (Android 14/15)
- [x] **Izin Just-in-Time**: Kamera, Mikrofon, dan Notifikasi diminta secara kontekstual di layar Onboarding beserta penjelasan manfaat dan tautan Pengaturan bila ditolak permanen.
- [x] **Deklarasi Foreground Service Type**: `BroadcastForegroundService` mendeklarasikan `android:foregroundServiceType="camera|microphone"` dan menyertakan izin `FOREGROUND_SERVICE_CAMERA` & `FOREGROUND_SERVICE_MICROPHONE`.
- [x] **Photo Picker Modern**: Pemilihan sampul siaran menggunakan `ActivityResultContracts.PickVisualMedia` tanpa memerlukan izin baca seluruh penyimpanan (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES`).
