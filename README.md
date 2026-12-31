# BD Video Generator

Aplikasi Android native dari BD Studios untuk membuat video lewat API milik sendiri (BYOK). Pengguna hanya memasukkan **API Base URL** dan **API Key**; model, kemampuan, parameter, dan harga dibaca otomatis dari katalog provider (`GET {base}/models`). Tidak ada akun, server, atau token di aplikasi ini.

| Bagian | Isi |
|---|---|
| Bahasa | Kotlin, Jetpack Compose, Material 3 |
| Jaringan | OkHttp + Coroutines |
| Penyimpanan | Room (riwayat tanpa API key), Android Keystore (API key) |
| Latar belakang | WorkManager (antrian tugas, polling, unduh, notifikasi) |
| Pemutar | Media3 ExoPlayer |
| Min / target | Android 8.0 (API 26) / Android 15 (API 35) |
| Tema | Khas BD Studios: latar hitam grafit, aksen ungu `#7C3AED`, font Inter, gelap/terang/ikut sistem |

## Fitur

Halaman **Beranda** menampilkan logo BD, provider aktif (key tersamarkan), saldo, jumlah model, dan aktivitas terbaru. Halaman **Buat Video** memilih model video dari katalog lalu menampilkan form yang hanya berisi parameter yang didukung model itu: prompt, negative prompt, gambar awal, gambar referensi (dengan batas jumlah), durasi (daftar, slider rentang, atau tidak ada), resolusi, rasio aspek, fps, seed, dan audio. Parameter yang tidak ada di katalog model tidak ditampilkan dan tidak dikirim. Halaman **Model Explorer** menampilkan semua model per kategori (Video, Image, Text, Audio, TTS, STT, Multimodal) dengan pencarian, filter provider, detail kemampuan, harga, dan spesifikasi mentah dari provider. Halaman **API Manager** menambah, mengedit, menghapus, memilih provider aktif, menguji koneksi, dan memperbarui katalog. Halaman **Riwayat** berisi thumbnail, status (Menunggu / Diproses / Mengunduh / Selesai / Gagal / Dibatalkan), progres, pesan error, putar (streaming ExoPlayer), simpan ke galeri (`Movies/BD Video Generator`), bagikan, batalkan, coba lagi, dan hapus. **Pengaturan** mengatur tema, jeda cek status, unduh hanya via Wi-Fi, notifikasi, pembersihan file sementara, informasi keamanan, dan tentang aplikasi.

Setiap tugas disimpan di Room sebagai Pending, Processing, Downloading, Completed, Failed, atau Cancelled. WorkManager menjalankan tugas di latar belakang dalam jendela 8 menit per putaran lalu melanjutkan dengan backoff, sehingga HP yang tidur tidak memutus polling. Video diunduh ke folder aplikasi dulu, baru disalin ke galeri bila diminta.

## Keamanan API Key

API key dienkripsi AES-256-GCM dengan kunci yang dibuat di Android Keystore dan tidak pernah keluar dari sana. Yang disimpan di database hanyalah `v1:<iv+chiphertext>` dan empat karakter terakhir key. Key tidak ditampilkan penuh (ada tombol "Lihat" sementara), tidak ada interceptor log, tidak ikut laporan crash (backup dan auto-backup dimatikan), dan tidak tertanam di APK. Peringatan: key dikirim langsung dari HP ke provider yang Anda masukkan; pakai key khusus aplikasi ini, bukan key dengan izin penuh.

## Instalasi

1. Unduh `apk/BD-Video-Generator-1.0.10-debug.apk` atau `apk/BD-Video-Generator-1.0.10-release.apk` ke HP.
2. Izinkan "Instal aplikasi tidak dikenal" untuk file manager/browser Anda, lalu buka APK dan pilih Instal.
3. Saat pertama dibuka, izinkan notifikasi bila diminta (dipakai saat video selesai).
4. Buka tab **API**, ketuk **Tambah provider**, isi:
   - Nama: bebas, mis. `Mortera Cloud`
   - API Base URL: `https://mortera.cloud/v1`
   - Jenis API: **Otomatis** (URL mortera.cloud dikenali sebagai Mortera Cloud)
   - API Key: `mrt-...`
5. Tekan **Simpan**. Aplikasi otomatis menjalankan tes koneksi (`/key`, `/credits`) dan membaca katalog (`/models`). Hasilnya muncul di kartu provider.
6. Buka **Buat Video**, pilih model, tulis prompt, tekan **Generate**.

Debug dan release memakai `applicationId` berbeda (`app.bdstudios.videogenerator.debug` dan `app.bdstudios.videogenerator`), jadi keduanya bisa terpasang bersamaan.

## Membangun APK dari sumber

Prasyarat: JDK 17 atau 21, Android SDK dengan platform 35 dan build-tools 35.0.0.

```bash
export ANDROID_HOME=/path/ke/android-sdk
export JAVA_HOME=/path/ke/jdk
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew :app:assembleDebug      # -> app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease    # -> app/build/outputs/apk/release/app-release.apk
./gradlew :app:testDebugUnitTest  # unit test (MockWebServer + Robolectric)
```

Untuk rilis ke toko, buat keystore sendiri dan ubah `signingConfigs.release` di `app/build.gradle.kts`:

```bash
keytool -genkeypair -v -keystore bd-release.jks -alias bd -keyalg RSA -keysize 4096 -validity 10000
```

Versi saat ini: `1.0.10` (versionCode 10000).

## Struktur proyek

```
app/src/main/java/app/bdstudios/videogenerator/
  BdApp.kt            wadah dependensi (DB, vault, HTTP, file)
  data/               Room (providers, models, jobs), repositori, preferensi, file
  security/           SecretKey (tidak pernah dicetak), KeyVault AES-256-GCM + Keystore
  net/                Endpoints (deteksi adapter dari URL), Http (OkHttp), ApiError
  discovery/          ModelInfo, GenerationSpec (walker spesifikasi generasi), Catalogue
  video/              adapter video, JobEngine (create → poll → unduh), JobWorker, notifikasi
  ui/                 tema BD, komponen, MainActivity + navigasi bawah, layar, player
app/src/test/         unit test (core, jaringan, mesin tugas, Room)
docs/                 panduan provider dan Mortera
reference/            sumber open-source yang dirujuk (lisensi masing-masing)
```

Panduan menambah provider baru ada di [docs/PROVIDERS.md](docs/PROVIDERS.md). Catatan API Mortera Cloud ada di [docs/MORTERA.md](docs/MORTERA.md).

## Pengujian

Unit test memakai MockWebServer untuk API tiruan dan Robolectric untuk Android API (Base64, Room, Context). Cakupannya: normalisasi URL dan deteksi adapter, enkripsi/dekripsi key dan penolakan data yang diubah, pembacaan bentuk error OpenAI, pembacaan spesifikasi generasi, kategorisasi model, discovery `/models` dengan header Bearer, status katalog tidak tersedia, body permintaan (hanya field yang didukung), polling status, unduhan stream, `Retry-After`, alur create → poll → unduh pada mesin tugas, jalur gagal dan batal, serta riwayat yang tidak memuat key.

Langkah manual yang perlu dicoba di perangkat: instal APK, tambah provider dengan key asli, Generate satu video pendek, lihat notifikasi, putar, simpan ke galeri, bagikan, batalkan, coba lagi, hapus, dan uji pembersihan file sementara.

## Lisensi dan kredit

Kode aplikasi: © BD Studios. Lisensi aplikasi ada di [LICENSE](LICENSE). Kredit pihak ketiga dan lisensi sumber open-source yang disalin ke `reference/` ada di [NOTICE.md](NOTICE.md) dan [THIRD_PARTY.md](THIRD_PARTY.md). Teks lisensi pihak ketiga disimpan apa adanya di folder masing-masing karena diwajibkan oleh lisensi tersebut.
