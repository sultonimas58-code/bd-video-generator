# Catatan API Mortera Cloud

Dokumen ini merangkum bagian API Mortera Cloud yang dipakai BD Video Generator. Salinan dokumentasi asli (Markdown) dan skema OpenAPI ada di `reference/mortera-api/`. Bila dokumentasi resmi berbeda dari catatan ini, dokumentasi resmilah yang berlaku.

| Aspek | Nilai |
|---|---|
| Base URL | `https://mortera.cloud/v1` (OpenAI SDK kompatibel) |
| Autentikasi | `Authorization: Bearer mrt-...` (atau `x-api-key`) |
| Header tambahan | `X-Title: BD Video Generator`, `Idempotency-Key` acak untuk POST `/videos` |
| Error | Bentuk OpenAI `{"error":{"message","type","code","isRetryable"}}`, header `Retry-After` bila ada |

Endpoint yang dipakai:

| Endpoint | Fungsi di aplikasi |
|---|---|
| `GET /models` | Katalog: id, nama, arsitektur (modalitas), `supported_parameters`, `capabilities`, `pricing`, `generation_spec` |
| `GET /key` | Label key, tier, `allowed_models` |
| `GET /credits` | `balance_idr`, `held_idr`, `available_idr` (ditampilkan sebagai saldo) |
| `POST /videos` | Membuat tugas video |
| `GET /videos/{id}` | Status `queued`, `processing`, `completed`, `failed` |
| `GET /videos/{id}/content` | Stream MP4 (butuh header otorisasi) |

Body `POST /videos` yang dikirim (hanya yang dimiliki model):

```json
{
  "model": "id-model",
  "prompt": "...",
  "duration": 6,
  "aspect_ratio": "16:9",
  "resolution": "720p",
  "fps": 30,
  "seed": 123,
  "generate_audio": true,
  "start_image": {"url": "data:image/jpeg;base64,..."},
  "reference_images": [{"url": "data:image/jpeg;base64,..."}]
}
```

Nilai `duration`, `aspect_ratio`, dan `resolution` diambil dari `generation_spec` model masing-masing; aplikasi tidak menampilkan pilihan yang tidak disebut model. Mortera tidak mendokumentasikan nama anggota `generation_spec` secara rinci, jadi aplikasi membacanya secara umum (`GenerationSpec`): daftar detik, daftar rasio, daftar resolusi, batas fps, seed/audio/reference, serta tarif per detik per tier.

Pembatalan: API tidak menyediakan endpoint pembatalan tugas video. Tombol Batal menghentikan polling di HP; saldo yang ditahan otomatis dilepas oleh Mortera paling lambat 2 jam.
