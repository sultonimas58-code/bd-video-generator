# OpenPix (漫小白 API) — catatan integrasi

Sumber: https://fast.openpix.cc/docs/video-v2.html , https://openpix.cc/docs/examples/mxb-video-v2.py

- Base: https://openpix.cc atau https://fast.openpix.cc ; header `Authorization: Bearer <key>`.
- GET /v1/models = daftar model (OpenAI list). GET /v1/videos/models = tabel kemampuan (tanpa key): id, text_to_video, needs, durations, resolutions, aspect_ratios, media roles.
- Submit (recommended): POST /v1/videos/requests/{request_id} (uuid 8–100 char). Body: model, prompt, duration(int detik), resolution(480p/720p/1080p), aspect_ratio("16:9"), generate_audio, media:[{role,url}].
  - roles: first_frame, last_frame (1 masing2), reference_image, reference_video, reference_audio, character_image, motion_video.
  - Body limit 1 MiB → media harus URL HTTPS yang bisa dibaca server.
- Receipt: GET /v1/videos/requests/{id} → {request_id, state: dispatching|accepted|unconfirmed|rejected, remote_id?, task_id?, next_action}. remote_id → query task.
- Task: GET /v1/videos/{id} → status queued|in_progress|completed|failed. Download GET /v1/videos/{id}/content (mp4; bisa redirect, Bearer hanya ke origin openpix). HEAD/Range didukung.
- Upload media: POST /v2/video-uploads {sha256, bytes, mime} → {id, chunk_bytes, offset}; loop PUT /v2/video-uploads/{id}/{offset} body binary "application/octet-stream" → {offset, url}; selesai bila ada url (https://openpix.cc/v2/video-inputs/...). URL ~24 jam.
- Poll 3–5 dtk; Retry-After.
- Contoh model: seedance-2.x, kling-v4.5-preview (16 dtk, 480p, first frame), happywan (4–45s), muse-video-2.0 (hanya reference_image), pixverse-v7-line-t, magi-2.5-line-t, gemini-omni, grok-imagine-video.
- 409 submission_unconfirmed → simpan error.data.task_id.
