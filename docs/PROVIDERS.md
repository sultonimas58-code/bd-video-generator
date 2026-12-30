# Menambah Provider

Aplikasi ini tidak menebak format API. Semua yang ditampilkan di form berasal dari jawaban `GET {base}/models` milik provider. Provider baru masuk lewat tiga bagian: satu jenis adapter, satu pembaca katalog, dan (bila API-nya membuat video) satu adapter video. Tiga bagian itu dipilih lewat `Provider.resolved`, yaitu nilai `AdapterKind` hasil `Endpoints.detect(baseUrl)` atau pilihan pengguna di API Manager.

## 1. Mendaftarkan jenis API

Tambahkan nilai ke enum di `net/Provider.kt`:

```kotlin
enum class AdapterKind(val key: String) {
    AUTO("auto"),
    MORTERA("mortera"),
    OPENAI("openai"),
    VENDOR_BARU("vendor_baru");   // key ini disimpan di database
}
```

Lalu kenali URL-nya di `Endpoints.detect` supaya pengguna tidak perlu memilih manual:

```kotlin
if (host == "api.vendorbaru.com") return AdapterKind.VENDOR_BARU
```

`Endpoints.root` juga menormalkan base URL (menambahkan `/v1`, dsb.). Tambahkan aturan untuk provider Anda di sana bila perlu.

## 2. Katalog (discovery)

`discovery/Catalogue.kt` berisi antarmuka `Catalogue` dengan dua fungsi: `models()` mengembalikan daftar `ModelInfo`, `check()` mengisi kartu "Tes koneksi". Buat implementasinya:

```kotlin
class VendorBaruCatalogue(private val http: Http) : Catalogue {
    override suspend fun models(provider: Provider, key: SecretKey): List<ModelInfo> {
        val body = http.json(provider, key, "GET", "/models")   // ApiException otomatis dari kode non-2xx
        val data = body.optJSONArray("data") ?: throw CatalogueUnavailable("Provider ini tidak punya katalog.")
        return (0 until data.length()).mapNotNull { i ->
            data.optJSONObject(i)?.let { ModelMapper.fromVendorBaru(provider.id, it) }
        }
    }
    override suspend fun check(provider: Provider, key: SecretKey) = CheckResult(true, "Terhubung · ${models(provider, key).size} model")
}
```

Daftarkan di `Catalogues.forProvider`. Aturan penting:

- Bila provider tidak menyediakan `/models`, lempar `CatalogueUnavailable` dengan pesan yang jelas. Aplikasi akan menampilkan "Katalog otomatis tidak tersedia" dan tidak membuka input Model ID manual.
- Isi `ModelInfo.caps` hanya untuk kemampuan yang benar-benar disebut provider. `Cap` adalah himpunan tetap: `TEXT_TO_VIDEO`, `IMAGE_TO_VIDEO`, `START_IMAGE`, `END_IMAGE`, `REFERENCE_IMAGES`, `NEGATIVE_PROMPT`, `DURATION`, `RESOLUTION`, `ASPECT_RATIO`, `SIZE`, `FPS`, `SEED`, `AUDIO`, `VISION`, `REASONING`, `TOOLS`. Form generator membaca daftar ini; kemampuan yang tidak ada tidak ditampilkan.
- `durations`, `durationMin`, `durationMax`, `durationDefault`, `resolutions`, `ratios`, `fpsMax`, `maxReferenceImages` hanya diisi dari nilai yang disebut provider. Bila format spesifikasi mirip dengan Mortera (objek `generation_spec`), `GenerationSpec.fromModel` dapat dipakai; walker itu mengenali kunci berdasarkan bentuk dan kata kunci (`duration`, `ratio`, `resolution`, `fps`, `price`, `unit`, dst.) sehingga tidak terikat pada satu ejaan.
- Kategori (`ModelCategory`) diambil dari modalitas input/output; bila tidak ada, dari kata di id model (`categorize`).

## 3. Adapter video

Implementasikan `video/VideoAdapter` (create, status, download, cancel) di `video/Video.kt` dan daftarkan di `VideoAdapters.forProvider`. Kontraknya:

- `create()` mengirim hanya field yang tidak null di `VideoRequest`. Field `null` berarti model tidak mendukung parameter itu (form sudah menyaring).
- `status()` memetakan status provider ke `JobStatus` lewat `JobStatus.of(raw)`; status yang tidak dikenal dianggap Pending.
- `download()` menulis ke `OutputStream` yang diberikan; `JobEngine` menyalurkannya ke file sementara lalu memindahkannya setelah utuh.
- Bila provider tidak punya endpoint pembatalan, kembalikan `false` (lihat Mortera). Tombol Batal tetap ada dan menghentikan tugas di HP.

Provider yang belum punya adapter video tetap muncul di Explorer, tetapi tombol Generate dinonaktifkan dengan pesan "Provider ini belum punya adapter video".

## 4. Tes

Tambahkan tes MockWebServer di `app/src/test/.../NetworkTest.kt` yang meniru jawaban provider (daftar model, create, status, isi file) dan cek header otorisasi serta body permintaan. Tes tidak boleh memakai key asli atau jaringan luar.
