# LokaMusic — Pemutar Musik Lokal Android

Aplikasi pemutar musik offline untuk Android berbasis **Kotlin + Jetpack Compose + Material 3 + Media3 (ExoPlayer)**.

## Fitur Utama
- **Auto-Scan Audio Lokal (`MediaStore`):** Mendukung MP3, FLAC, WAV, AAC, M4A, OGG, OPUS dengan izin `READ_MEDIA_AUDIO` (Android 13+) dan `READ_EXTERNAL_STORAGE` (Android 12 ke bawah).
- **6 Tab Navigasi + Search:**
  - `Beranda`: Hero card pemutar aktif, daftar Baru Diputar, Album, dan Baru Ditambahkan.
  - `Lagu`: Daftar lagu, sort (Judul A-Z, Terbaru, Artis, Durasi), tombol Acak Semua, serta indikator equalizer animasi.
  - `Album`: Grid album dengan cover art, detail lagu, tombol Putar Semua & Acak.
  - `Artis`: Daftar artis & jumlah album/lagu.
  - `Folder`: Browsing lagu berdasarkan folder penyimpanan.
  - `Playlist`: Favorit, Baru Diputar, dan Custom Playlist (buat, ganti nama, hapus, tambah/hapus lagu).
- **Background Playback & Notifikasi Media:** Memakai `MediaSessionService` (`PlaybackService`) sehingga musik tetap jalan saat layar mati dan muncul kontrol di notifikasi/lockscreen.
- **Now Playing Fullscreen:** Seekbar interaktif, animasi skala cover art, haptic feedback, Shuffle, Repeat (Off / All / One), Playback Speed (`0.5x`–`2.0x`), Queue Manager (termasuk bersihkan antrean), Equalizer 5-band + Bass Boost (tersimpan otomatis), Sleep Timer, dan Info Detail Lagu.

## Struktur Project
- `app/src/main/java/com/lokamusic/player/model/MusicModels.kt` — Model data (`Track`, `AlbumGroup`, `UserPlaylist`, `EqualizerState`, `SleepTimerState`).
- `app/src/main/java/com/lokamusic/player/data/TrackRepository.kt` — Pemindai file audio lokal via `MediaStore`.
- `app/src/main/java/com/lokamusic/player/data/PlaylistStorage.kt` — Penyimpanan lokal Favorit, Riwayat, Playlist, dan konfigurasi Equalizer/Bass Boost.
- `app/src/main/java/com/lokamusic/player/audio/AudioEffectsManager.kt` — Equalizer 5-band, preset, dan Bass Boost dengan persistensi otomatis.
- `app/src/main/java/com/lokamusic/player/audio/SleepTimerManager.kt` — Timer berhenti otomatis & berhenti di akhir lagu.
- `app/src/main/java/com/lokamusic/player/service/PlaybackService.kt` — `MediaSessionService` + `ExoPlayer`.
- `app/src/main/java/com/lokamusic/player/ui/MusicViewModel.kt` — State management & jembatan `MediaController`.
- `app/src/main/java/com/lokamusic/player/ui/components/` — Komponen reusable (`AlbumArt`, `MiniPlayer`, `TrackRow`, `EqualizerBars`, `SharedCards`, `Dialogs`, `Formatters`).
- `app/src/main/java/com/lokamusic/player/ui/screens/` — Halaman `HomeScreen`, `LibraryScreens`, dan `NowPlayingScreen`.
- `app/src/main/java/com/lokamusic/player/MainActivity.kt` — Entry point UI & runtime permission handler.

## Cara Build APK
Project ini membutuhkan koneksi internet (Wi-Fi/kuota) saat pertama kali mengunduh dependency Gradle & Android SDK:
1. **Via Android Studio:** Buka folder project ini, tunggu Gradle sync selesai, lalu pilih **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
2. **Via GitHub Actions:** Push project ke GitHub, workflow `.github/workflows/build-apk.yml` akan otomatis menghasilkan artifact `LokaMusic-debug-apk`.
3. **Via Device (Termux/AGY):** Install `openjdk-17`, `gradle`, `aapt2`, `d8`, `apksigner`, siapkan Android SDK `platforms/android-34/android.jar`, lalu build dengan `-Pandroid.aapt2FromMavenOverride=$PREFIX/bin/aapt2`.
