# Pihak Ketiga

## Sumber yang disalin ke `reference/`

Salinan ini disimpan lengkap tanpa tautan ke repositori luar, untuk rujukan desain dan data. Kode aplikasi di `app/` adalah tulisan sendiri dan tidak menyalin kode dari sumber-sumber ini.

| Folder | Sumber | Pemilik | Lisensi |
|---|---|---|---|
| `reference/arcreel` | ArcReel — platform produksi video AI | Pollo3470 dan kontributor ArcReel | GNU AGPL v3.0 (lihat `reference/arcreel/LICENSE` dan `reference/arcreel/NOTICE`) |
| `reference/arcreel-catalog` | Katalog model video/image (data harga, durasi, resolusi) | ArcReel | MIT (lihat `reference/arcreel-catalog/LICENSE`) |
| `reference/arcreel-market` | Kumpulan endpoint dan skill pemanggilan model | ArcReel | MIT (lihat `reference/arcreel-market/LICENSE`) |
| `reference/kotlin-quickstart` | Contoh klien Android untuk platform API | Wiro | MIT (lihat `reference/kotlin-quickstart/LICENSE`) |
| `reference/mortera-api` | Dokumentasi Markdown dan OpenAPI Mortera Cloud | Mortera Cloud | Dokumentasi teknis API |

Catatan: lisensi AGPL v3.0 milik ArcReel mewajibkan notice dan tautan ke proyek aslinya tetap utuh di salinan. Teks itu sengaja tidak dihapus dari `reference/arcreel/NOTICE` dan `LICENSE`. ArcReel tidak dibundel ke dalam APK.

## Pustaka yang dipakai APK

| Pustaka | Lisensi |
|---|---|
| AndroidX (core, activity, lifecycle, navigation, work, core-splashscreen) | Apache License 2.0 |
| Jetpack Compose, Material 3, Material Icons | Apache License 2.0 |
| Room | Apache License 2.0 |
| AndroidX Media3 (ExoPlayer) | Apache License 2.0 |
| OkHttp, Okio | Apache License 2.0 |
| Kotlin stdlib dan kotlinx.coroutines | Apache License 2.0 |
| Coil | Apache License 2.0 |
| Inter (font) | SIL Open Font License 1.1 |

## Pengujian

JUnit, MockWebServer, Robolectric, AndroidX Test, Truth, org.json.

## Kredit

Tema, logo, dan identitas visual BD Studios berasal dari aplikasi BD Studios milik BD Studios. Kontribusi komunitas (ONNX, Concat, dan lainnya) dicatat terpisah sebagai kontributor proyek BD Studios.
