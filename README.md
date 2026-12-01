# LokaMusic — Pemutar Musik Lokal Android

Aplikasi pemutar musik offline untuk Android berbasis **Kotlin + Jetpack Compose + Material 3 + Media3 (ExoPlayer)**.

## Fitur Utama
- **Auto-Scan Audio Lokal (`MediaStore`):** Mendukung MP3, FLAC, ALAC, WAV, AIFF, AAC, M4A, OGG, OPUS, WMA, APE, DSD/WV dengan izin `READ_MEDIA_AUDIO` (Android 13+) dan `READ_EXTERNAL_STORAGE` (Android 12 ke bawah).
- **Audio Engine & FFmpeg Decoder (`Media3` + `media3-ffmpeg-decoder`):** Mendukung decoding multi-format lossless, output float presisi tinggi (`HI_RES_AUTO` / `FLOAT_32`), USB DAC bit-perfect (Android 14+), dan deteksi device output aktif.
- **Info Detail Lagu & Badge Kualitas:** Membaca codec, bitrate, sample rate, bit depth, channel, tag lengkap, dan menampilkan badge kualitas (`HI-RES LOSSLESS`, `LOSSLESS`, `HIGH QUALITY`, `STANDARD`).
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
- `app/src/main/java/com/lokamusic/player/model/MusicModels.kt` — Model data (`Track`, `TrackDetailedMetadata`, `AudioQualityTier`, `AppSettings`, `ActiveAudioOutputInfo`, `LyricsData`, `AlbumGroup`, `UserPlaylist`, `EqualizerState`, `SleepTimerState`).
- `app/src/main/java/com/lokamusic/player/data/TrackRepository.kt` — Pemindai file audio lokal via `MediaStore` dengan filter folder.
- `app/src/main/java/com/lokamusic/player/data/AudioMetadataReader.kt` — Pembaca metadata detail (codec, sample rate, bit depth, tag, embedded lyrics).
- `app/src/main/java/com/lokamusic/player/data/AppSettingsManager.kt` — Persistensi pengaturan audio & library.
- `app/src/main/java/com/lokamusic/player/data/LyricsParser.kt` & `LyricsRepository.kt` — Parser dan loader lirik `.lrc` / embedded.
- `app/src/main/java/com/lokamusic/player/data/PlaylistStorage.kt` — Penyimpanan lokal Favorit, Riwayat, Playlist, dan konfigurasi Equalizer/Bass Boost.
- `app/src/main/java/com/lokamusic/player/audio/AudioEngineController.kt` — Deteksi device output audio, USB DAC bit-perfect, dan status FFmpeg decoder.
- `app/src/main/java/com/lokamusic/player/audio/AudioEffectsManager.kt` — Equalizer 5-band, preset, dan Bass Boost dengan persistensi otomatis.
- `app/src/main/java/com/lokamusic/player/audio/SleepTimerManager.kt` — Timer berhenti otomatis & berhenti di akhir lagu.
- `app/src/main/java/com/lokamusic/player/service/PlaybackService.kt` — `MediaSessionService` + `ExoPlayer` + FFmpeg extension renderer.
- `app/src/main/java/com/lokamusic/player/ui/MusicViewModel.kt` — State management & jembatan `MediaController`.
- `app/src/main/java/com/lokamusic/player/ui/components/` — Komponen reusable (`AlbumArt`, `AudioQualityBadge`, `MiniPlayer`, `TrackRow`, `EqualizerBars`, `SharedCards`, `Dialogs`, `Formatters`).
- `app/src/main/java/com/lokamusic/player/ui/screens/` — Halaman `HomeScreen`, `LibraryScreens`, dan `NowPlayingScreen`.
- `app/src/main/java/com/lokamusic/player/MainActivity.kt` — Entry point UI & runtime permission handler.

## Cara Build APK
Project ini membutuhkan koneksi internet (Wi-Fi/kuota) saat pertama kali mengunduh dependency Gradle & Android SDK:
1. **Via Android Studio:** Buka folder project ini, tunggu Gradle sync selesai, lalu pilih **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
2. **Via GitHub Actions:** Push project ke GitHub, workflow `.github/workflows/build-apk.yml` akan otomatis menghasilkan artifact `LokaMusic-debug-apk`.
3. **Via Device (Termux/AGY):** Install `openjdk-17`, `gradle`, `aapt2`, `d8`, `apksigner`, siapkan Android SDK `platforms/android-34/android.jar`, lalu build dengan `-Pandroid.aapt2FromMavenOverride=$PREFIX/bin/aapt2`.
