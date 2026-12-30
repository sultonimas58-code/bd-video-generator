# Internal notes (research + plan) — BD Video Generator

Sources (external info gathered):
- Mortera docs: https://mortera.cloud/docs (saved: /home/ubuntu/upload/mortera.cloud_docs_*.md)
- Mortera OpenAPI: https://mortera.cloud/openapi.json (saved /home/ubuntu/ref/mortera-openapi.json)
- llms.txt: https://mortera.cloud/llms.txt
- Mortera base: OpenAI SDK https://mortera.cloud/v1 ; auth Bearer mrt-... or x-api-key; header X-Title; optional Idempotency-Key; x-mortera-cloud-locale: en|id
- GET /v1/models -> {"object":"list","data":[{"id","object","type","name","display_name","owned_by","created","created_at","context_window","context_length","max_output_tokens","architecture":{"input_modalities":[],"output_modalities":[],"modality":"text+image->text"},"supported_parameters":[],"reasoning_efforts","reasoning_default","icon","capabilities":{"vision":true,"reasoning":true},"pricing":{"price_per_1m_idr":{"in","out","cache"}}}],"has_more","first_id","last_id"}
  - "Generation models add per-request or unit pricing and their generation spec." -> generation_spec (shape NOT documented; exact field names unknown)
- GET /v1/key -> data{label, allowed_models(null=all), tier}
- GET /v1/credits -> data{balance_idr, held_idr, available_idr}
- POST /v1/videos {model, prompt, duration(1-120, alias seconds), aspect_ratio (alias ratio), resolution (480p/720p/1080p/4k tier), size "WxH", width, height (<=7680), fps (1-120), seed(>=0), generate_audio bool, omni_reference_task_type edit|extend|auto, start_image{url} (HTTPS or data URL), end_image{url}, reference_images[{url}] max 30, reference_videos max 10, reference_audios max 10, image legacy, n=1, metadata} -> {"id":"vid_...","object":"video","model","status":"queued","created_at"}
  - Accepted duration/aspect_ratio/resolution values are model's own, read from model's generation_spec.
- GET /v1/videos/{id} -> status queued|processing|completed|failed (+error), maybe progress; billing settles on first completed poll
- GET /v1/videos/{id}/content -> video/mp4 stream (needs auth)
- No cancel route documented for video tasks; abandoned reserve released within 2h.
- Images: POST /v1/images/generations {model,prompt,n<=10,size,quality,response_format b64_json|url}; url expires 60 min. TTS POST /v1/audio/speech {model,input,voice}; STT POST /v1/audio/transcriptions multipart file,model; voices GET /v1/audio/voices?model=
- Errors (OpenAI shape): {"error":{"message","type","param","code","isRetryable","details"}} codes: invalid_request, request_rejected, context_length_exceeded, unauthorized(401), forbidden(403), free_model_requires_purchase, spend_cap_reached, model_not_found(404), not_found, idempotency_conflict(409), request_in_progress, request_too_large(413), invalid_host(421), model_unavailable(503/529), rate_limited(429), mortera_cloud_rate_limited, insufficient_quota(402/429), internal_error(500), upstream_error(502). Retry-After header when known. Anthropic shape {'type':'error','error':{type,message,code},request_id}.
- Free models: 5 requests/min cap; key format mrt-...

Reference repos cloned at /home/ubuntu/ref: ArcReel (AGPL-3.0 + NOTICE; 101M w/ .git), arcreel-catalog (MIT; catalog.json entries: maker,name,media_type video|image|text|audio,display_name,facts{durations,resolutions,max_reference_images,text_to_video,first_frame,last_frame,duration_constraints,...}, price{currency,meters[{meter,rows[{when,price}]}]}), arcreel-market (MIT), kotlin-quickstart (wiroai, check LICENSE), bd-studios-native (branding: BdDarkPalette page 0xFF0A0A0A, panel 0xFF111215, raised 0xFF1A1C20, field 0xFF202228, line 0xFF25272C, lineStrong 0xFF3A3D44, fg 0xFFF5F5F3, fgMuted 0xFF9C9D9C, fgDim 0xFF6B6865, accent 0xFF7C3AED, accentHover 0xFF8B5CF6, accentSoft 0x2E7C3AED; light page 0xFFF5F5F3, accent 0xFF6D28D9; danger 0xFFFF453A, warn 0xFFFFB340, green 0xFF30D158; kind colors video 0xFF3373D1, image 0xFF9F63D6, audio 0xFF34C46F, text 0xFFCF5A99). Logo: android res mipmap ic_launcher.png (192px, navy 0x0B1530, BD white + blue/red swoosh). Inter fonts in res/font.

Sandbox: Android SDK at /home/ubuntu/android-sdk (platforms 35, build-tools 35.0.0/34.0.0), JDK 21 at /usr/lib/jvm/java-21-openjdk-arm64. Gradle wrapper 8.12. gh logged in sultonimas58-code. Project at /home/ubuntu/bd-video-generator.

Plan status:
DONE: gradle files, manifest, res (strings id/en, themes, xml), data/Db.kt, security/KeyVault.kt, net/{ApiError,Provider,Http}.kt, discovery/{ModelInfo,GenerationSpec,Catalogue}.kt, video/Video.kt
TODO: repos (AppRepos.kt), Settings prefs, ImageSource (uri->bytes), JobRunner/Worker + notifications, UI theme + components + screens (Home, Generator, Explorer, ApiManager, History, Player, Settings), MainActivity, BdApp, tests (mock webserver), README/docs, vendor reference/, build debug+release, sign, push new repo, send APKs.
