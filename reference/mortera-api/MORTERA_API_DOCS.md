Mortera Cloud API Reference

# Documentation

Build against Mortera Cloud's gateway. Copy an endpoint below. Requests settle from reported input, output, and cache tokens in Rupiah. The wallet and the key's own spend cap decide admission; free models also carry a request cap.

GET`/v1/audio/languages`GET`/v1/audio/voices`GET`/v1/credits`GET`/v1/generation`GET`/v1/images/files/{id}`GET`/v1/key`GET`/v1/models`GET`/v1/responses/{id}`GET`/v1/videos/{id}`GET`/v1/videos/{id}/content`POST`/v1/assistants`POST`/v1/audio/speech`POST`/v1/audio/transcriptions`POST`/v1/audio/translations`POST`/v1/batches`POST`/v1/chat/completions`POST`/v1/completions`POST`/v1/conversations`POST`/v1/decisions`POST`/v1/embeddings`POST`/v1/files`POST`/v1/fine_tuning/jobs`POST`/v1/images/edits`POST`/v1/images/generations`POST`/v1/messages`POST`/v1/messages/count_tokens`POST`/v1/moderations`POST`/v1/rerank`POST`/v1/responses`POST`/v1/threads`POST`/v1/uploads`POST`/v1/vector_stores`POST`/v1/videos`DELETE`/v1/responses/{id}`

Mortera Cloud

On This Page

Search Documentation Sections

On This Page

Search Documentation Sections

Section 01

## One Gateway, Two Request Protocols

Mortera Cloud accepts OpenAI-style chat completions and Anthropic-style messages. The gateway resolves the requested catalog model, reserves balance for the admission estimate, selects a provider source, and settles against reported usage after delivery.

Supported Public Contract

Every route requires a Mortera Cloud key, except the hosted image URL. A call names a catalog model, and the walk asks a source that serves that model. A per-token model bills the returned input, output, and cache tokens at its price; a generation model bills per unit instead - per image, per second of video, per minute of transcribed audio, or per character of synthesized speech. Nested resource reads and deletes also pass the model as a query parameter.

Section 02

## Send a First Request

1. 01  
Create a Key  
Create your key in Panel > API Keys and copy it anytime from the key list.
2. 02  
Read the Catalog  
Call /v1/models and use an exact visible model id. Catalog availability is dynamic.
3. 03  
Send the Request  
Send it to /v1/chat/completions. Optionally include a unique Idempotency-Key per logical request to protect retries from duplicate settlement; one is generated automatically when absent.

cURL

```
curl https://mortera.cloud/v1/chat/completions \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -H "Content-Type: application/json" \  -d '{    "model": "YOUR_MODEL_ID",    "messages": [{"role": "user", "content": "Hello from Mortera Cloud"}],    "stream": false  }'
```

Section 03

## Create and Protect API Keys

Keys can restrict models and can carry their own spend cap. Authentication accepts either a Bearer token or x-api-key; Bearer wins if both are present.

Key Format

`mrt-...`

Every key starts with mrt- followed by a random secret. There is one key type: it works everywhere - production clients, the playground, any integration. Its model scope governs what it can do, and usage is billed to your account exactly the same either way.

Keys Stay Copyable

Keys are stored encrypted at rest, so you can copy the full value again from the API Keys console. They are still secrets: redact them from logs and never share them.

[Manage API Keys](https://panel.mortera.cloud/keys)

Section 04

## Use the Exact Production Base URL

The API is served over HTTPS at mortera.cloud. OpenAI clients usually include /v1 in baseURL; Anthropic clients append /v1/messages themselves and therefore use the origin. The panel lives on panel.mortera.cloud.

OpenAI SDK`https://mortera.cloud/v1`

Anthropic SDK`https://mortera.cloud`

| Client        | Configured Base URL      |
| ------------- | ------------------------ |
| OpenAI SDK    | https://mortera.cloud/v1 |
| Anthropic SDK | https://mortera.cloud    |

Every Endpoint Mortera Cloud Serves

`/v1/audio/languages`The language codes a transcription model accepts as language. Pass model as a query parameter; an empty list means the model detects the language itself.

`/v1/audio/voices`The voices a speech model offers, each id usable as the voice of a speech request. Pass model as a query parameter.

`/v1/credits`Balance for the key's account, in Rupiah.

`/v1/generation`One of your own settled requests by its request-id: tokens, cost in Rupiah, latency, duration, time to first token, outcome, and attempt count.

`/v1/images/files/{id}`Hosted bytes for a url image result. No API key is required; the URL expires after 60 minutes.

`/v1/key`The calling key's label, allowed model ids or null, and tier.

`/v1/models`The live catalog: every routable model with context window, output cap, modalities, supported parameters, capabilities, and pricing.

`/v1/responses/{id}`GET returns one stored response by id; DELETE removes it. Both are scoped to the calling key's account, and an expired or unknown id answers 404.

`/v1/videos/{id}`The status of a video task: queued, processing, completed or failed, with the error when it failed. Billing settles on the first completed poll.

`/v1/videos/{id}/content`Streams the finished mp4 of a completed video task.

`/v1/assistants`Assistant create and nested assistant routes. Every call names model.

`/v1/audio/speech`Speech synthesis for a speech model: a JSON body with model, input, and voice; the answer is the audio itself.

`/v1/audio/transcriptions`Transcription for a transcription model: a multipart upload with file and model; the answer is JSON, or plain text with response\_format text.

`/v1/audio/translations`Translation for a catalog model. The body must include model.

`/v1/batches`Batch create and nested batch routes. Every call names model.

`/v1/chat/completions`The primary surface: OpenAI Chat Completions with streaming (SSE), tools, tool results, parallel tool calls, reasoning, JSON/schema output, and idempotency. Non-streaming and streaming are both first-class - the stream field on your request alone decides which one you get.

`/v1/completions`The legacy text-completions surface: prompt in, text\_completion out, streaming chunk deltas included - for older CLIs and scripts that never moved to chat.

`/v1/conversations`Creates a conversation and returns its Mortera Cloud id, object type, and creation timestamp.

`/v1/decisions`Typed judgments over text, images, audio, and video: send state plus 1-64 questions (noul, choice, score) and receive an answers map with probabilities. No generated prose, no streaming, and billing on input tokens only.

`/v1/embeddings`OpenAI-shaped text embeddings for an embeddings model from /v1/models. Send a string or an array; the answer is the standard list shape with normalized prompt and total token usage.

`/v1/files`File create and nested file routes. Every call names model so the walk asks the source that serves it.

`/v1/fine_tuning/jobs`Fine-tuning job create and nested job routes. Every call names model.

`/v1/images/edits`Image editing for an image-capable model. Send multipart form data with model, prompt, and image; n and size are optional. The uploaded image may be any size the model's sources take.

`/v1/images/generations`Image generation for an image-capable model. A url result is a Mortera Cloud HTTPS address valid for 60 minutes. b64\_json stays inline. Provider hosts never appear.

`/v1/messages`Anthropic Messages: the same full pipeline (wallet, routing, failover, tools, billing) with Anthropic-native wire shapes, streaming events, and prompt-cache markers on caching-capable models.

`/v1/messages/count_tokens`Anthropic token count for a messages-shaped body. It does not create a completion.

`/v1/moderations`Classifies text for a catalog model. The walk asks a source that serves that model and bills returned input, output, and cache tokens.

`/v1/rerank`Ranks documents by relevance to a query for a rerank model from /v1/models. Send query plus one or more documents (strings or {text}); top\_n and return\_documents are optional. The answer lists index and relevance\_score, best first. Billing on input tokens only.

`/v1/responses`OpenAI Responses API: input items (text, images, function calls, function outputs), instructions, tools, reasoning effort, and the full streaming event grammar (response.created through response.completed). Translated at the edge onto the same routing, failover, and billing pipeline as chat.

`/v1/threads`Thread create and nested thread routes. Every call names model.

`/v1/uploads`Upload create and nested upload routes. Every call names model.

`/v1/vector_stores`Vector store create and nested store routes. Every call names model.

`/v1/videos`Video tasks for a video-capable model. POST creates a task and returns a Mortera Cloud id. Poll GET /v1/videos/{id}, then stream GET /v1/videos/{id}/content. Billing settles on the first completed poll.

| Endpoint                   | What It Supports                                                                                                                                                                                                                                                                                     |
| -------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| /v1/audio/languages        | The language codes a transcription model accepts as language. Pass model as a query parameter; an empty list means the model detects the language itself.                                                                                                                                            |
| /v1/audio/voices           | The voices a speech model offers, each id usable as the voice of a speech request. Pass model as a query parameter.                                                                                                                                                                                  |
| /v1/credits                | Balance for the key's account, in Rupiah.                                                                                                                                                                                                                                                            |
| /v1/generation             | One of your own settled requests by its request-id: tokens, cost in Rupiah, latency, duration, time to first token, outcome, and attempt count.                                                                                                                                                      |
| /v1/images/files/{id}      | Hosted bytes for a url image result. No API key is required; the URL expires after 60 minutes.                                                                                                                                                                                                       |
| /v1/key                    | The calling key's label, allowed model ids or null, and tier.                                                                                                                                                                                                                                        |
| /v1/models                 | The live catalog: every routable model with context window, output cap, modalities, supported parameters, capabilities, and pricing.                                                                                                                                                                 |
| /v1/responses/{id}         | GET returns one stored response by id; DELETE removes it. Both are scoped to the calling key's account, and an expired or unknown id answers 404.                                                                                                                                                    |
| /v1/videos/{id}            | The status of a video task: queued, processing, completed or failed, with the error when it failed. Billing settles on the first completed poll.                                                                                                                                                     |
| /v1/videos/{id}/content    | Streams the finished mp4 of a completed video task.                                                                                                                                                                                                                                                  |
| /v1/assistants             | Assistant create and nested assistant routes. Every call names model.                                                                                                                                                                                                                                |
| /v1/audio/speech           | Speech synthesis for a speech model: a JSON body with model, input, and voice; the answer is the audio itself.                                                                                                                                                                                       |
| /v1/audio/transcriptions   | Transcription for a transcription model: a multipart upload with file and model; the answer is JSON, or plain text with response\_format text.                                                                                                                                                       |
| /v1/audio/translations     | Translation for a catalog model. The body must include model.                                                                                                                                                                                                                                        |
| /v1/batches                | Batch create and nested batch routes. Every call names model.                                                                                                                                                                                                                                        |
| /v1/chat/completions       | The primary surface: OpenAI Chat Completions with streaming (SSE), tools, tool results, parallel tool calls, reasoning, JSON/schema output, and idempotency. Non-streaming and streaming are both first-class - the stream field on your request alone decides which one you get.                    |
| /v1/completions            | The legacy text-completions surface: prompt in, text\_completion out, streaming chunk deltas included - for older CLIs and scripts that never moved to chat.                                                                                                                                         |
| /v1/conversations          | Creates a conversation and returns its Mortera Cloud id, object type, and creation timestamp.                                                                                                                                                                                                        |
| /v1/decisions              | Typed judgments over text, images, audio, and video: send state plus 1-64 questions (noul, choice, score) and receive an answers map with probabilities. No generated prose, no streaming, and billing on input tokens only.                                                                         |
| /v1/embeddings             | OpenAI-shaped text embeddings for an embeddings model from /v1/models. Send a string or an array; the answer is the standard list shape with normalized prompt and total token usage.                                                                                                                |
| /v1/files                  | File create and nested file routes. Every call names model so the walk asks the source that serves it.                                                                                                                                                                                               |
| /v1/fine\_tuning/jobs      | Fine-tuning job create and nested job routes. Every call names model.                                                                                                                                                                                                                                |
| /v1/images/edits           | Image editing for an image-capable model. Send multipart form data with model, prompt, and image; n and size are optional. The uploaded image may be any size the model's sources take.                                                                                                              |
| /v1/images/generations     | Image generation for an image-capable model. A url result is a Mortera Cloud HTTPS address valid for 60 minutes. b64\_json stays inline. Provider hosts never appear.                                                                                                                                |
| /v1/messages               | Anthropic Messages: the same full pipeline (wallet, routing, failover, tools, billing) with Anthropic-native wire shapes, streaming events, and prompt-cache markers on caching-capable models.                                                                                                      |
| /v1/messages/count\_tokens | Anthropic token count for a messages-shaped body. It does not create a completion.                                                                                                                                                                                                                   |
| /v1/moderations            | Classifies text for a catalog model. The walk asks a source that serves that model and bills returned input, output, and cache tokens.                                                                                                                                                               |
| /v1/rerank                 | Ranks documents by relevance to a query for a rerank model from /v1/models. Send query plus one or more documents (strings or {text}); top\_n and return\_documents are optional. The answer lists index and relevance\_score, best first. Billing on input tokens only.                             |
| /v1/responses              | OpenAI Responses API: input items (text, images, function calls, function outputs), instructions, tools, reasoning effort, and the full streaming event grammar (response.created through response.completed). Translated at the edge onto the same routing, failover, and billing pipeline as chat. |
| /v1/threads                | Thread create and nested thread routes. Every call names model.                                                                                                                                                                                                                                      |
| /v1/uploads                | Upload create and nested upload routes. Every call names model.                                                                                                                                                                                                                                      |
| /v1/vector\_stores         | Vector store create and nested store routes. Every call names model.                                                                                                                                                                                                                                 |
| /v1/videos                 | Video tasks for a video-capable model. POST creates a task and returns a Mortera Cloud id. Poll GET /v1/videos/{id}, then stream GET /v1/videos/{id}/content. Billing settles on the first completed poll.                                                                                           |

You Decide Streaming - And Whether Usage Rides It

Nothing on the gateway forces a transport: the stream field on your request alone decides streamed or non-streamed, on every endpoint that accepts it. On Chat Completions and legacy completions, stream\_options.include\_usage selects whether usage appears: omitted or true keeps usage frames (the gateway's default so dashboards always settle), while an explicit false removes every usage frame per the OpenAI convention. Anthropic streams always carry usage in message\_delta, and a Responses stream carries it in response.completed. Billing is unaffected either way, because Mortera Cloud always captures usage upstream.

Section 05

## Request Headers

Every endpoint except the hosted image URL requires authentication. POST routes also accept an optional unique Idempotency-Key; when absent, one is generated automatically. Header names are case-insensitive.

`Authorization: Bearer <key>`Preferred authentication form for OpenAI-compatible callers.Required

`x-api-key: <key>`Alternative authentication form, commonly used by Anthropic clients.Alternative

`anthropic-version: 2023-06-01`Sent automatically by Anthropic SDKs and forwarded to Anthropic-protocol sources.Optional

`anthropic-beta: <feature>`Enables Anthropic beta features on sources that support them; forwarded as sent.Optional

`Idempotency-Key: <unique>`Identifies one logical request and protects retries from duplicate settlement. Generated automatically when absent.Optional

`Content-Type: application/json`Declares the JSON request body.JSON requests

`x-mortera-cloud-locale: en | id | zh-CN`Overrides localized gateway error messages; otherwise the account locale is used.Optional

`Accept-Language: en | id | zh-CN`Fallback for localized gateway errors when x-mortera-cloud-locale is absent.Optional

`X-Title: <app name>`Names your app in your request details. X-OpenRouter-Title is read the same way.Optional

`HTTP-Referer: <https://your.app>`Your app's site. Credits the app by its domain when X-Title is absent.Optional

`x-session-id: <conversation id>`Names the conversation so its turns stay on the source that last served it. Returned as session\_id by GET /v1/generation.Optional

| Header                           | Requirement   | Purpose                                                                                                                    |                                                                                   |
| -------------------------------- | ------------- | -------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------- |
| Authorization: Bearer <key>      | Required      | Preferred authentication form for OpenAI-compatible callers.                                                               |                                                                                   |
| x-api-key: <key>                 | Alternative   | Alternative authentication form, commonly used by Anthropic clients.                                                       |                                                                                   |
| anthropic-version: 2023-06-01    | Optional      | Sent automatically by Anthropic SDKs and forwarded to Anthropic-protocol sources.                                          |                                                                                   |
| anthropic-beta: <feature>        | Optional      | Enables Anthropic beta features on sources that support them; forwarded as sent.                                           |                                                                                   |
| Idempotency-Key: <unique>        | Optional      | Identifies one logical request and protects retries from duplicate settlement. Generated automatically when absent.        |                                                                                   |
| Content-Type: application/json   | JSON requests | Declares the JSON request body.                                                                                            |                                                                                   |
| x-mortera-cloud-locale: en \| id | zh-CN         | Optional                                                                                                                   | Overrides localized gateway error messages; otherwise the account locale is used. |
| Accept-Language: en \| id        | zh-CN         | Optional                                                                                                                   | Fallback for localized gateway errors when x-mortera-cloud-locale is absent.      |
| X-Title: <app name>              | Optional      | Names your app in your request details. X-OpenRouter-Title is read the same way.                                           |                                                                                   |
| HTTP-Referer: <https://your.app> | Optional      | Your app's site. Credits the app by its domain when X-Title is absent.                                                     |                                                                                   |
| x-session-id: <conversation id>  | Optional      | Names the conversation so its turns stay on the source that last served it. Returned as session\_id by GET /v1/generation. |                                                                                   |

Section 06

## OpenAI-Compatible Chat Completions

POST /v1/chat/completions accepts the common chat shape: model, messages (text and images), system messages, temperature, top\_p, stop, max\_tokens or max\_completion\_tokens, stream, tools, tool\_choice, and parallel\_tool\_calls. All of these bridge correctly to an Anthropic-protocol source, multi-turn tool-call history included. response\_format/structured\_outputs, n, logprobs/top\_logprobs, and provider-specific sampling extras (frequency\_penalty, presence\_penalty, seed, logit\_bias) have no Anthropic equivalent and are only honored on a native OpenAI route - bridged to Anthropic, they are dropped rather than mistranslated.

cURLJavaScriptPython

```
curl https://mortera.cloud/v1/chat/completions \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -H "Content-Type: application/json" \  -d '{    "model": "YOUR_MODEL_ID",    "messages": [      {"role": "system", "content": "Answer concisely."},      {"role": "user", "content": "What is idempotency?"}    ],    "max_tokens": 300,    "stream": false  }'
```

Section 07

## Anthropic-Compatible Messages

POST /v1/messages accepts model, system, messages (text and images), max\_tokens, temperature, top\_p, stop\_sequences, stream, tools, and tool\_choice (including disable\_parallel\_tool\_use). All of these bridge correctly to an OpenAI-protocol source, multi-turn tool-call history included. Extended thinking content and provider-specific tool types (for example built-in web search) have no OpenAI equivalent and are only honored on a native Anthropic route.

cURLJavaScriptPython

```
curl https://mortera.cloud/v1/messages \  -H "x-api-key: $MORTERA_CLOUD_API_KEY" \  -H "Content-Type: application/json" \  -d '{    "model": "YOUR_MODEL_ID",    "max_tokens": 300,    "system": "Answer concisely.",    "messages": [{"role": "user", "content": "What is idempotency?"}],    "stream": false  }'
```

Section 08

## Discover Available Models

GET /v1/models returns active models that are visible in the picker, permitted by the key, and backed by at least one enabled provider route. Anything the catalog lists is dispatchable, so a listed id never fails with model\_unavailable for want of a route. It requires authentication but does not require Idempotency-Key.

cURL

```
curl https://mortera.cloud/v1/models \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY"
```

### Catalog Response

Each item includes its canonical id, display name, provider label, context window and output cap, input and output modalities, supported parameters, capabilities, icon, creation time, and current pricing. Generation models add per-request or unit pricing and their generation spec. Reasoning models add reasoning\_efforts: exactly the reasoning\_effort levels the model's sources list, ascending from none to ultra, read from the sources' own listings; a model none of whose sources lists a level carries none. reasoning\_default is the level the model runs at when a request names none, present only when every source that names a default agrees.

JSON

```
{  "object": "list",  "data": [{    "id": "MODEL_ID",    "object": "model",    "type": "model",    "name": "Model Name",    "display_name": "Model Name",    "owned_by": "provider",    "created": 1786900000,    "created_at": "2026-11-07T04:12:09.000Z",    "context_window": 128000,    "context_length": 128000,    "max_output_tokens": 16384,    "architecture": {      "input_modalities": ["text", "image"],      "output_modalities": ["text"],      "modality": "text+image->text"    },    "supported_parameters": ["max_tokens", "temperature", "tools", "response_format"],    "reasoning_efforts": ["low", "medium", "high"],    "reasoning_default": "medium",    "icon": "/logos/providers/provider.svg",    "capabilities": { "vision": true, "reasoning": true },    "pricing": {      "price_per_1m_idr": { "in": 0, "out": 0, "cache": 0 },    }  }],  "has_more": false,  "first_id": "MODEL_ID",  "last_id": "MODEL_ID"}
```

Section 09

## Read Responses, Usage, and Billing

Non-streaming success responses preserve the requested inbound protocol. Mortera Cloud normalizes usage and returns billing metadata in the mortera-cloud-billing response header, not in a body object.

### OpenAI

JSON

```
{  "id": "chatcmpl_...",  "object": "chat.completion",  "model": "YOUR_MODEL_ID",  "choices": [{    "index": 0,    "message": { "role": "assistant", "content": "..." },    "finish_reason": "stop"  }],  "usage": {    "prompt_tokens": 42,    "completion_tokens": 18,    "prompt_tokens_details": { "cached_tokens": 0 }  }}# response header: mortera-cloud-billing: {"charge_idr":125.5}
```

### Anthropic

JSON

```
{  "id": "msg_...",  "type": "message",  "role": "assistant",  "model": "YOUR_MODEL_ID",  "content": [{ "type": "text", "text": "..." }],  "stop_reason": "end_turn",  "usage": {    "input_tokens": 42,    "output_tokens": 18  }}# response header: mortera-cloud-billing: {"charge_idr":125.5}
```

Billing Fields Depend on the Selected Mode

The header includes mode and charge\_idr. Optional fields such as reserve\_overrun and settlement appear when applicable.

### Responses Are Stored by Default

POST /v1/responses stores each response for 30 days unless you send store: false; playground traffic is never stored. GET /v1/responses/{id} returns it and DELETE removes it. Send previous\_response\_id to continue a stored response, or create a durable conversation with POST /v1/conversations and pass its id as conversation. previous\_response\_id and conversation cannot be combined.

### Hosted Tools Choose a Capable Source

Function tools and hosted tools both work. Web search works on every chat route: the web\_search tool here, web\_search\_options on /v1/chat/completions, and the web\_search\_\* server tool on /v1/messages. It runs on models whose /v1/models entry lists web\_search\_options, and each search bills at the model's pricing.web\_search\_idr on top of tokens (at most max\_uses searches, 5 when unset). code\_interpreter, computer\_use, and MCP (an https server\_url) are forwarded to a source that supports them; file\_search needs an OpenAI-native source. A tool no source of the model can run never fails the request: the request is answered without it.

### Read the Calling Key

GET /v1/key returns data.label, data.allowed\_models, and data.tier. allowed\_models is null when the key can use every routable model.

JSON

```
{  "data": {    "label": "Gateway Production",    "allowed_models": null,    "tier": "builder"  }}
```

Section 10

## Streaming Is Server-Sent Events

Set stream: true on /v1/chat/completions, /v1/messages, /v1/completions, or /v1/responses. Mortera Cloud responds with text/event-stream, relays chunks as they arrive, and settles asynchronously from usage found in the stream.

Cross-Protocol Streaming Is Transformed Live

The gateway bridges JSON and streamed SSE between OpenAI and Anthropic alike. When the selected source speaks the other protocol, each event is translated into your inbound protocol's own wire format as it arrives - content, tool calls, and the final usage and stop reason all carry through, with no buffering beyond the translation itself. Anthropic-protocol sources automatically receive prompt-cache markers on the stable prefix when the model supports caching; requests that already manage cache markers are left untouched.

If a stream omits final usage, Mortera Cloud still bills the output already delivered - from the provider's mid-stream counts when they arrived, otherwise from the streamed characters. A completed stream idempotency record replays as a small non-stream JSON marker, so do not reconnect a completed stream with the same key.

### Headers Arrive Within 3 Seconds

When an admitted streaming request has no answer after 3 seconds (the gateway is still trying sources), the 200 and text/event-stream headers are sent at once and a ': processing' SSE comment follows every 10 seconds; every SSE parser ignores comments. The answer, or the error, then arrives inside the stream. This applies to Chat Completions, legacy completions, Messages, and Responses. Refusals before admission (authentication, balance, spend cap, idempotency, request cap) keep their HTTP status.

### A Failed Stream Ends Cleanly

A stream that fails after its headers were sent ends in your protocol's own grammar, so the client stops instead of waiting on a silent socket. Chat Completions gets one chat.completion.chunk carrying the branded error plus a choice whose finish\_reason is 'error', then \[DONE\]. Legacy completions get the same as a text\_completion chunk with empty text. /v1/messages gets an error event, and /v1/responses a response.failed event.

SSE

```
: processing data: {"id":"chatcmpl-mortera-cloud-...","object":"chat.completion.chunk","created":1786900000,"model":"YOUR_MODEL_ID","error":{"message":"...","type":"server_error","param":null,"code":"model_unavailable","isRetryable":true},"choices":[{"index":0,"delta":{"content":""},"finish_reason":"error"}]} data: [DONE]
```

Section 11

## Basic Tool Calling

Native protocol requests pass tool definitions through. The bridge converts function/tool definitions, tool\_choice, and tool results in both directions, and reconstructs tool calls in the target protocol's own shape - OpenAI tool\_calls become Anthropic tool\_use blocks and back, including every prior turn in multi-turn history, single or parallel calls, and both non-streaming responses and live streams.

JSON

```
{  "model": "YOUR_MODEL_ID",  "messages": [{"role": "user", "content": "Weather in Jakarta?"}],  "tools": [{    "type": "function",    "function": {      "name": "get_weather",      "description": "Get the current weather",      "parameters": {        "type": "object",        "properties": { "city": { "type": "string" } },        "required": ["city"]      }    }  }]}
```

Recursive Tool Schemas Are Flattened Automatically

Agent clients (Claude Code, Cline, Kilo, and similar) routinely send tool definitions whose JSON Schemas reference themselves through local '$ref' pointers, plus assistant history that echoes reasoning blocks, and many upstream providers reject those outright. Mortera Cloud normalizes all of it before dispatch: local schema references are expanded inline with a bounded depth (remaining cycles become a permissive node), inert reasoning-echo content parts are dropped, tool results without content become empty text, and object-valued tool arguments are serialized - so agent tool calling works against every model on both protocols without any client-side changes. Requests that already conform are passed through untouched.

Provider-Specific Tool Types and Extended Thinking Stay Native

Function/tool calling - single or parallel, any tool\_choice mode - is bridged reliably in both directions, streaming included. Server tools (web search, code execution, MCP, and other typed tools) are routed automatically to a source that runs them. Extended thinking content has no equivalent on the other protocol and is not reconstructed across it. For that, route to a source matching your inbound protocol, or execute tools in your application and send the result in the next request (with a fresh Idempotency-Key if you rely on retry protection).

Section 12

## Images, Video, Audio, And Embeddings

One key covers every modality, and every request names the canonical Mortera Cloud model id. Responses carry normalized usage and never reveal which source served the request - the catalog's output modalities tell you which surface a model speaks.

### Text Embeddings

Send a string or an array of up to 2048 strings; the response carries one vector per input plus prompt and total token usage. encoding\_format (float or base64), dimensions, and user are optional.

cURL

```
curl https://mortera.cloud/v1/embeddings \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -H "Content-Type: application/json" \  -d '{    "model": "YOUR_EMBEDDING_MODEL_ID",    "input": "Mortera Cloud, one key for every modality"  }'
```

JSON

```
{  "object": "list",  "data": [{ "object": "embedding", "index": 0, "embedding": [-0.08142313, -0.01452982, ...] }],  "model": "YOUR_EMBEDDING_MODEL_ID",  "usage": { "prompt_tokens": 9, "total_tokens": 9 }}
```

### Rerank

A rerank model scores each document against the query and returns them best first: index is the document's position in your request and relevance\_score its score. top\_n keeps only the best N, and return\_documents echoes each document's text. Billing is on input tokens only, like embeddings.

cURL

```
curl https://mortera.cloud/v1/rerank \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -H "Content-Type: application/json" \  -d '{    "model": "YOUR_RERANK_MODEL_ID",    "query": "Which city is the capital of France?",    "documents": ["Berlin is the capital of Germany.", "Paris is the capital of France."],    "top_n": 2,    "return_documents": true  }'
```

JSON

```
{  "object": "list",  "model": "YOUR_RERANK_MODEL_ID",  "results": [    { "index": 1, "relevance_score": 0.9871, "document": { "text": "Paris is the capital of France." } },    { "index": 0, "relevance_score": 0.0213, "document": { "text": "Berlin is the capital of Germany." } }  ],  "usage": { "prompt_tokens": 24, "total_tokens": 24 }}
```

### Image Generation

Images return as base64 in b64\_json, or as a Mortera Cloud URL when you ask for url; the URL expires after 60 minutes. PNG, JPEG, WebP, and GIF signatures are preserved. size, quality, response\_format, output\_format, background, moderation, and output\_compression are optional; n is accepted up to the model's generation spec.

cURL

```
curl https://mortera.cloud/v1/images/generations \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -H "Content-Type: application/json" \  -d '{    "model": "YOUR_IMAGE_MODEL_ID",    "prompt": "a red circle on white",    "n": 1,    "size": "1024x1024",    "quality": "low"  }'
```

Image Models Work From Chat Too

You do not have to call this endpoint from a special integration: send a normal chat completion to an image model - your message is the prompt - and Mortera Cloud routes it through the images pipeline internally, with the same billing and the same model list. Video models keep the dedicated task API below, because a video is a polled job rather than a single response.

### Image Edits

POST /v1/images/edits takes multipart form data with model, prompt, and image (any size the model's sources take) and returns the same shape as image generation. n and size are optional.

cURL

```
curl https://mortera.cloud/v1/images/edits \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -F model=YOUR_IMAGE_MODEL_ID \  -F prompt="make the background blue" \  -F image=@photo.png
```

### Text To Speech

GET /v1/audio/voices lists the model's voices (gender, language and region, accent, description) and the settings it accepts. Then send model, input and voice; how long an input may be is the model's sources' own limit. The answer is the audio itself. speed, and the voice-source settings volume, pitch, emotion and language\_boost, are honored only within the ranges that model lists; a value it does not accept is refused, never dropped. Grok voices also perform speech tags written into input, such as \[pause\], \[laugh\] or \[sigh\]; the Playground's Expressive Mode inserts them. A model priced per character bills the input's characters, counted before dispatch.

cURL

```
curl https://mortera.cloud/v1/audio/voices?model=YOUR_SPEECH_MODEL_ID \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" curl https://mortera.cloud/v1/audio/speech \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -H "Content-Type: application/json" \  -d '{    "model": "YOUR_SPEECH_MODEL_ID",    "input": "Hello from Mortera Cloud",    "voice": "VOICE_ID_FROM_THE_LIST"  }' \  --output speech.mp3
```

### Speech To Text

Upload the audio as multipart file (any size the model's sources take) with model, and optionally language; GET /v1/audio/languages lists the language codes the model accepts (an empty list means it detects the language itself). The answer is JSON with text, verbose\_json adds segments, and response\_format text answers plain text. A model priced per minute bills the file's duration, read from the file before dispatch.

cURL

```
curl https://mortera.cloud/v1/audio/transcriptions \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -F model=YOUR_TRANSCRIPTION_MODEL_ID \  -F file=@speech.mp3
```

JSON

```
{ "text": "Hello from Mortera Cloud" }
```

### Video Generation

Video generation is asynchronous: create a task, poll its status until completed, then stream the finished mp4 from the content endpoint. The id Mortera Cloud returns is the only one you ever see - the upstream task id stays internal. Billing settles on the first completed poll; an abandoned task's reserve is released within two hours.

cURL

```
# 1. Create the task - the id Mortera Cloud mints is the only id you ever see.curl https://mortera.cloud/v1/videos \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -H "Content-Type: application/json" \  -d '{    "model": "YOUR_VIDEO_MODEL_ID",    "prompt": "a cat walks across a sunny room",    "seconds": 5,    "size": "480p"  }'# -> {"id":"vid_...","object":"video","model":"YOUR_VIDEO_MODEL_ID","status":"queued","created_at":...} # 2. Poll until completed.curl https://mortera.cloud/v1/videos/vid_... \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" # 3. Stream the finished mp4.curl https://mortera.cloud/v1/videos/vid_.../content \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -o video.mp4
```

Always Canonical

Every error, every model name, and every id in a media response is Mortera Cloud's own. Provider identities, status codes, and raw upstream bodies never appear in a customer response.

Section 13

## Billing, Reserve, and Fallback

Mortera Cloud bills every request against the account's balance in Rupiah. Requests reserve what they need before dispatch and settle on reported usage after delivery.

Balance

Reserves IDR for estimated input and affordable output, then debits actual input, output, and cache usage at the model's price snapshot.

### Admission Reserves Before Provider Dispatch

Admission estimates input tokens from request content. The balance must cover that estimate and at least one output token per requested choice. Output is capped to what the funds can cover, and that amount is reserved. A unit-priced model reserves its rate times the request's units instead (images, video seconds, audio minutes, or characters). Actual usage settles on success. Provider 4xx responses and all-source failures release the holds with no customer debit.

### Insufficient Balance Refuses Admission

If the balance cannot cover the full requested output or a unit-priced generation, the request fails admission with insufficient\_quota. Disable fallback chains if you want the key refused outright instead of failing over to another model.

Section 14

## Provider Routing and Failover

The public model id stays constant while Mortera Cloud chooses among configured sources for that model.

* Active pairs on active sources need an endpoint, credentials, and a compatible request size. Open or benched circuits remain candidates but dispatch after healthy pairs.
* Candidates are ranked by a live route score built from the last five minutes of traffic on each source: error rate, invalid tool calls, load refusals, time to first token, and generation speed, each compared with the model's other sources. Price is not part of it, because you pay the model's own price whichever source serves. The first source is drawn among those within 1.25x of the best score, weighted toward the best score (1/score^4), so comparable sources share the load and a clearly better one takes most of it. A source without recent traffic counts as typical, which is also how a recovered source wins traffic back. A source that fails a customer request with a provider-side error is ordered behind healthy sources for every walk without a pin of its own: the third failure in a row within ten minutes demotes it for one hour, and each later lapse-then-fail doubles the window up to 24 hours. A load refusal demotes it for one minute, or for the Retry-After it named, at most the base hour. A customer success lifts the demotion and its strikes. The operator's priority only breaks ties.
* Every provider failure that is not caused by your request advances to the next candidate in the same request: network and TLS errors, provider 4xx and 5xx responses, malformed or empty responses, and error payloads sent with a 200\. The router makes two passes over the ordered candidates, then retries after a short backoff while your client stays connected. A source that refused for good - the model is missing there, its key or balance was rejected, or its endpoint is wrong - is not asked again in the same request, and neither is a source that answered 400 to the same body. If every attempted candidate fails, the request fails with a canonical error.
* The walk stops early only when the failure is your own: a context window every provider confirms you exceeded (context\_length\_exceeded, or prompt is too long on /v1/messages), insufficient balance (insufficient\_quota) or the key's spend cap (spend\_cap\_reached), or a client that disconnected. Image, video and embedding requests that a provider's safety policy refuses also stop there, and return as request\_rejected. A chat request that a source's content filter declines goes to the next source, and returns as request\_rejected when no source serves it. When every source rejects a request with a 400, it returns as invalid\_request. A 400, 413, 422, or 451 refuses your request body, not the source, so it never pushes that source down for other customers.
* Follow-up turns of one conversation stay on the source that last served it, for 24 hours without a turn (refreshed on every read and success), until that source fails. A conversation is named by session\_id in the body, the x-session-id header, prompt\_cache\_key, or the older cache\_affinity\_key and cacheAffinityKey; without one, by its first system message and first other message. session\_id and the affinity keys are not forwarded to the provider; prompt\_cache\_key is. Every pin belongs to one API key and one session or device: another session or device on the same key and model keeps a pin of its own, and a conversation recognised by its opening is separate on each device. A conversation with no pin of its own yet starts on the source that last served the same API key on that model from the same device; that device pin also lapses after 24 hours without use.
* Keeping a conversation on one source reuses that source's warm prompt cache. If your system prompt changes between turns, send the same session\_id on every turn so the conversation keeps its source.
* Reasoning models think before the first token. When speed matters more than depth, send a lower reasoning\_effort (or the provider's equivalent) - Mortera Cloud sends it as given to a source that lists that level. A source that does not list it gets the request without it, so the request still goes through at that source's default, never at a level you did not ask for. A value that names no level (anything other than none, minimal, low, medium, high, xhigh, max or ultra) is removed, so the model runs at its default, and it is listed in the mortera-cloud-ignored-params response header. GET /v1/models lists the levels each model's sources list.

Section 15

## Steer Routing Per Request

Optional fields in the request body change how one request is routed. They are read by Mortera Cloud and removed before the request reaches a provider. A malformed value answers 400 invalid\_request with details.field naming the field.

`models`Works on both protocols. Up to 3 model ids, tried in order when the requested model cannot serve. Replaces the API key's own fallback list for this request.

`fallbacks`/v1/messages only, as \[{'model': '...'}\]. The Anthropic-shaped alias for models; sending both is a 400\. On an OpenAI-shaped route it is removed, not acted on, and listed in mortera-cloud-ignored-params.

`provider.sort`throughput or latency (or {'by': ...}) orders sources on that one axis instead of the route score; latency is the time each source takes to acknowledge a request with its response headers. price is accepted but not acted on, because you pay the model's own price whichever source serves; it is listed in mortera-cloud-ignored-params as provider.sort.

`provider.max_price`prompt and completion in IDR per 1M tokens, request in IDR per request, judged against the model's price. Over the ceiling, the request moves to its fallback models; with none left it is refused with 400 invalid\_request before anything is reserved. image is accepted and ignored.

`provider.require_parameters`true routes only to sources marked as supporting the tools, structured output, or image input your request uses.

`provider.allow_fallbacks`false tries only the top-ranked source, with no failover to another one.

`plugins`\[{'id': 'response-healing', 'enabled': false}\] turns healing off; \[{'id': 'context-compression'}\] turns compression on.

`transforms`\['middle-out'\] turns context compression on.

| Field                        | Behavior                                                                                                                                                                                                                                                                                                                                                       |
| ---------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| models                       | Works on both protocols. Up to 3 model ids, tried in order when the requested model cannot serve. Replaces the API key's own fallback list for this request.                                                                                                                                                                                                   |
| fallbacks                    | /v1/messages only, as \[{'model': '...'}\]. The Anthropic-shaped alias for models; sending both is a 400\. On an OpenAI-shaped route it is removed, not acted on, and listed in mortera-cloud-ignored-params.                                                                                                                                                  |
| provider.sort                | throughput or latency (or {'by': ...}) orders sources on that one axis instead of the route score; latency is the time each source takes to acknowledge a request with its response headers. price is accepted but not acted on, because you pay the model's own price whichever source serves; it is listed in mortera-cloud-ignored-params as provider.sort. |
| provider.max\_price          | prompt and completion in IDR per 1M tokens, request in IDR per request, judged against the model's price. Over the ceiling, the request moves to its fallback models; with none left it is refused with 400 invalid\_request before anything is reserved. image is accepted and ignored.                                                                       |
| provider.require\_parameters | true routes only to sources marked as supporting the tools, structured output, or image input your request uses.                                                                                                                                                                                                                                               |
| provider.allow\_fallbacks    | false tries only the top-ranked source, with no failover to another one.                                                                                                                                                                                                                                                                                       |
| plugins                      | \[{'id': 'response-healing', 'enabled': false}\] turns healing off; \[{'id': 'context-compression'}\] turns compression on.                                                                                                                                                                                                                                    |
| transforms                   | \['middle-out'\] turns context compression on.                                                                                                                                                                                                                                                                                                                 |

provider.order, only, ignore, quantizations, data\_collection, zdr, enforce\_distillable\_text, preferred\_min\_throughput, preferred\_max\_latency, unknown plugins, unknown transforms, preset, and route are accepted but not acted on, because a request never sees or picks Mortera Cloud's upstream sources. They are listed in the mortera-cloud-ignored-params response header. Any other provider field is a 400.

cURL

```
curl https://mortera.cloud/v1/chat/completions \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -H "Content-Type: application/json" \  -d '{    "model": "YOUR_MODEL_ID",    "models": ["YOUR_FALLBACK_MODEL_ID"],    "session_id": "chat-42",    "provider": {      "sort": "latency",      "max_price": { "prompt": 20000, "completion": 80000 }    },    "plugins": [{ "id": "context-compression" }],    "messages": [{"role": "user", "content": "Hello from Mortera Cloud"}]  }'
```

Response Healing Is On by Default

A non-streaming answer to a json\_schema or json\_object response\_format on Chat Completions or the Responses API whose content does not parse as JSON is repaired when it can be done without guessing: a code fence or prose around the JSON, trailing commas, unquoted keys, or closing brackets missing after a complete value. An answer cut by its token limit (finish\_reason length) is left as it is.

Context Compression Is Opt-In

With context-compression or middle-out, a conversation longer than the model's context window loses whole turns from its middle until it fits. The system messages, the first turn, and the latest turn always stay, and a tool call stays with its result. It runs before your balance is reserved, so you pay for what is actually sent. When even the shortest form cannot fit, the request goes out unchanged.

Section 16

## Opt-In Response Cache

Send x-mortera-cloud-cache: true on /v1/chat/completions, /v1/messages, or /v1/completions to reuse an earlier answer. An identical request on the same API key and endpoint within the cache lifetime is answered from the stored response: it reaches no source, costs nothing, adds no usage row, and every usage count in it reads zero. Identical means the exact same body; a different field order is a different request. A stored answer is skipped when the API key may no longer use the model, so the request gets the key's normal refusal.

`x-mortera-cloud-cache: true`Turns the cache on for this request.Request

`x-mortera-cloud-cache-ttl`Seconds a fresh answer is kept, 1 to 86400\. Default 300.Request

`x-mortera-cloud-cache-clear: true`Deletes the stored answer first, so this request is answered fresh and stored again.Request

`x-mortera-cloud-cache-status`HIT when the answer came from the cache, MISS when it came from a source.Response

`x-mortera-cloud-cache-age`On a HIT, seconds since the answer was stored.Response

`x-mortera-cloud-cache-ttl`The lifetime the stored answer was given.Response

| Header                            | Direction | Purpose                                                                              |
| --------------------------------- | --------- | ------------------------------------------------------------------------------------ |
| x-mortera-cloud-cache: true       | Request   | Turns the cache on for this request.                                                 |
| x-mortera-cloud-cache-ttl         | Request   | Seconds a fresh answer is kept, 1 to 86400\. Default 300.                            |
| x-mortera-cloud-cache-clear: true | Request   | Deletes the stored answer first, so this request is answered fresh and stored again. |
| x-mortera-cloud-cache-status      | Response  | HIT when the answer came from the cache, MISS when it came from a source.            |
| x-mortera-cloud-cache-age         | Response  | On a HIT, seconds since the answer was stored.                                       |
| x-mortera-cloud-cache-ttl         | Response  | The lifetime the stored answer was given.                                            |

cURL

```
curl -i https://mortera.cloud/v1/chat/completions \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -H "Content-Type: application/json" \  -H "x-mortera-cloud-cache: true" \  -H "x-mortera-cloud-cache-ttl: 600" \  -d '{"model": "YOUR_MODEL_ID", "messages": [{"role": "user", "content": "Hello"}]}'# first call:              x-mortera-cloud-cache-status: MISS# same call within 600 s:  x-mortera-cloud-cache-status: HIT#                          x-mortera-cloud-cache-age: 12
```

Only Complete Answers Are Stored

An error, a refusal, a stream that did not finish, an answer larger than 2 MiB, and playground traffic are never stored. The Responses API is not cached.

Section 17

## Look Up One Request

Every /v1 response carries request-id and x-request-id. GET /v1/generation?id= with that id returns the request's settled record, for your own account only.

cURL

```
curl "https://mortera.cloud/v1/generation?id=req_..." \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY"
```

JSON

```
{  "data": {    "id": "req_...",    "model": "YOUR_MODEL_ID",    "created_at": "2026-11-07T04:12:09.000Z",    "tokens_prompt": 42,    "tokens_completion": 18,    "tokens_cached": 0,    "total_cost_idr": 125.5,    "refunded_idr": 0,    "latency_ms": 610,    "duration_ms": 2310,    "ttft_ms": 840,    "success": true,    "error_code": null,    "cancelled": false,    "attempts": 1,    "session_id": null  }}
```

latency\_ms is the time from sending the request to the source until the source acknowledged it with response headers. duration\_ms is the whole request, from arrival to settlement, and ttft\_ms is arrival to the first output. attempts is how many source attempts the request made; sources stay masked. cancelled is true when your client disconnected first. session\_id is the x-session-id header the request sent, or the body's session\_id when the header is absent, or null.

404 Until the Request Settles

The record exists once the request has settled, a moment after the response ends. Until then, for a response-cache hit (which writes no record), and for an id from another account, the endpoint answers 404 not\_found.

Section 18

## Typed Decisions

POST /v1/decisions asks a decisions model for a typed judgment instead of generated prose. Send a state (text or JSON) plus 1-64 questions of type noul (yes/no), choice, or score, with optional images, audio, or video frames, and receive an answers map with probabilities and confidence. The model must be a decisions model from /v1/models (capabilities.decisions is true).

cURL

```
curl https://mortera.cloud/v1/decisions \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY" \  -H "Content-Type: application/json" \  -d '{    "model": "YOUR_DECISIONS_MODEL_ID",    "state": "I was charged twice this month. Please refund the duplicate payment.",    "questions": {      "is_refund": { "type": "noul", "instructions": "Is the customer asking for a refund?" },      "category": {        "type": "choice",        "instructions": "Which team should handle the request?",        "criteria": { "billing": "Payments and subscriptions", "technical": "Product support" }      }    }  }'
```

JSON

```
{  "model": "YOUR_DECISIONS_MODEL_ID",  "answers": {    "is_refund": { "type": "noul", "noul": 0.9999 },    "category": { "type": "choice", "choice": "billing", "probabilities": { "billing": 0.98, "technical": 0.02 }, "confidence": 0.98 },    "urgency": { "type": "score", "score": 2, "legend": { "0": "Not urgent", "1": "Somewhat urgent", "2": "Very urgent" }, "probabilities": { "0": 0.001, "1": 0.19, "2": 0.809 }, "confidence": 0.71 }  },  "usage": { "input_tokens": 48, "output_tokens": 0, "total_tokens": 48 }}
```

A score answer carries \`score\` plus a \`legend\` map from scale index to label; \`probabilities\` uses the same indices.

### Question Shapes

noul accepts an optional criteria object of extra instructions. choice requires criteria with at least two options, each a label mapped to a description or null. score requires criteria as an array of at least two labels; the answer's legend mirrors that array.

### Optional Media

Attach up to 8 images, one audio input, or one video object with 1-16 frame strings and an optional fps. An extra object is passed through for model-specific controls.

No Streaming

This endpoint does not stream. A request with stream set to true is refused with invalid\_request instead of being silently downgraded.

Decisions bill input tokens only: usage.input\_tokens is the billable count and output\_tokens is always 0\. Context limits apply to the state and questions text.

Section 19

## Idempotency and Safe Retries

Idempotency is scoped by user, API key, endpoint, and key value. The gateway hashes the complete JSON body and retains records for one day by default (the panel's security window setting).

Same Key, Same Body

A completed non-stream request replays its stored status and response without a second provider call or debit.

Same Key, Different Body

Returns 409 idempotency\_conflict. Never recycle keys across logical requests.

Request Still Running

Returns 409 request\_in\_progress. Wait and retry the identical body with the same key.

Retry Algorithm

Reuse the same key and exact body after a transport failure, 500, or 502\. Honor Retry-After when present and apply bounded exponential backoff with jitter.

Section 20

## Balance, Spend Caps, and Request Caps

A priced request is admitted when the balance covers the input estimate and at least one output token per requested choice. Output is capped to the affordable amount. There is no burst throttle, no concurrent-stream slot, and no daily spend quota. The API key's own spend cap can still refuse a request, and Mortera Cloud caps free-model requests (or every model when an admin turns that on) from Gateway Routing. The default is 5 requests per minute per account.

BalancePer account, rupiah429 on OpenAI-shaped routes or 402 on /v1/messages when the balance has no spendable funds. An in-flight request is reserved at admission and settled against actual usage; if the provider delivers output without a usage frame, tokens are estimated from the delivered bytes so the hold is never frozen.

Key Spend CapPer API key, optional; total rupiah403 spend\_cap\_reached before any provider call when the key's cap cannot cover the request. The account balance is untouched; raise or remove the cap in the panel.

Free-Model Request CapFree models by default; admin-selectable per account, API key, or IP429 mortera\_cloud\_rate\_limited with Retry-After and x-ratelimit-limit, x-ratelimit-remaining (0), and x-ratelimit-reset. The default is 5 requests per minute per account. An admin can apply the cap to every model.

| Limit                  | Scope                                                                | Behavior                                                                                                                                                                                                                                                                                                      |
| ---------------------- | -------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Balance                | Per account, rupiah                                                  | 429 on OpenAI-shaped routes or 402 on /v1/messages when the balance has no spendable funds. An in-flight request is reserved at admission and settled against actual usage; if the provider delivers output without a usage frame, tokens are estimated from the delivered bytes so the hold is never frozen. |
| Key Spend Cap          | Per API key, optional; total rupiah                                  | 403 spend\_cap\_reached before any provider call when the key's cap cannot cover the request. The account balance is untouched; raise or remove the cap in the panel.                                                                                                                                         |
| Free-Model Request Cap | Free models by default; admin-selectable per account, API key, or IP | 429 mortera\_cloud\_rate\_limited with Retry-After and x-ratelimit-limit, x-ratelimit-remaining (0), and x-ratelimit-reset. The default is 5 requests per minute per account. An admin can apply the cap to every model.                                                                                      |

Check Your Panel And Credits Endpoint

GET /v1/credits reports balance\_idr, held\_idr, and available\_idr for the key's account. A provider's load refusal (rate\_limited) carries Retry-After only.

cURL

```
curl https://mortera.cloud/v1/credits \  -H "Authorization: Bearer $MORTERA_CLOUD_API_KEY"
```

JSON

```
{  "data": {    "balance_idr": 250000,    "held_idr": 1250,    "available_idr": 248750  }}
```

Section 21

## Canonical Errors and Retry Policy

Errors arrive in each protocol's own shape, so official SDKs and coding tools classify them natively: /v1/messages answers Anthropic's {'type':'error','error':{'type','message','code'},'request\_id'} and every other route OpenAI's {'error':{'message','type','param','code','isRetryable'}}. The stable Mortera Cloud error.code and a localized message ride in both, and some errors add details. Where the two protocols' retry rules differ the status follows the route (the HTTP column shows OpenAI / Anthropic). Every /v1 response carries request-id and x-request-id, the id the request shows on your usage page; quote it to support. Retry-After is sent when there is a concrete delay.

JSON

```
{  "error": {    "message": "The Mortera Cloud wallet cannot cover this request's maximum cost. Top up, or send a smaller prompt or max_tokens, then retry.",    "type": "insufficient_quota",    "param": null,    "code": "insufficient_quota",    "isRetryable": false,    "details": { "balanceHint": true, "modes": [] }  }}# Cache-Control: no-store
```

400`invalid_request`Malformed JSON body, invalid parameters, a malformed request control or cache header, or a malformed Idempotency-Key in a Mortera Cloud request. details.field names the field when one is at fault.Fix Before Retrying

400`request_rejected`Every source refused this specific request while the model itself is healthy (an attachment, a tool definition, or content the model cannot accept), or the model's safety or copyright filter declined the prompt (details.reason is content\_policy, or no\_image\_returned when an image model gave no picture and no reason). You are not charged. Change the request before retrying.Fix Before Retrying

400`context_length_exceeded`The prompt does not fit the context window of any source serving the model (the providers decide, never an estimate). Each protocol gets its own standard error so coding tools compact the conversation and retry on their own: OpenAI-compatible routes return code context\_length\_exceeded ('This model's maximum context length is M tokens. However, your messages resulted in N tokens...'), /v1/messages returns Anthropic's invalid\_request\_error 'prompt is too long: N tokens > M maximum', and a streamed /v1/responses request ends with a response.failed event carrying context\_length\_exceeded.Shorten or Compact the Conversation

401`unauthorized`The Mortera Cloud API key is missing, invalid, revoked, or unknown.Fix Before Retrying

403`forbidden`The Mortera Cloud account is inactive, or the key is not permitted to use the requested model.Fix Before Retrying

403`free_model_requires_purchase`This free model unlocks after the account's first package purchase. Buy any package, then retry.Fix Before Retrying

403`spend_cap_reached`The API key's own spend cap cannot cover this request. The account balance is untouched; raise or remove the key's cap in the panel, or use another key.Raise or Remove the Key's Spend Cap

404`model_not_found`The model id is absent from the Mortera Cloud catalog, inactive, retired, or admin-only.Fix Before Retrying

404`not_found`The path or method does not exist on Mortera Cloud - check the endpoint path against the reference table above.Fix Before Retrying

409`idempotency_conflict`This Idempotency-Key was already used at Mortera Cloud with a different request body.Fix Before Retrying

409`request_in_progress`An identical Idempotency-Key request is still in flight at Mortera Cloud and has not reached terminal state.Retry Same Body and Key

413`request_too_large`Every source of the model refused the request for its size, or the body passed the 128 MB transport ceiling; split or shrink the payload.Fix Before Retrying

421`invalid_host`The request's Host header is not an allowed API host - use https://mortera.cloud.Fix Before Retrying

503 / 529`model_unavailable`Mortera Cloud maintenance is active, or every eligible source failed: transient failures get a second pass of the chain, and a source that refused for good is not asked twice. The model is marked Degraded until a later request succeeds. A Retry-After of 5 seconds accompanies it.Switch Model or Retry Later

429`rate_limited`Every eligible upstream source is temporarily refusing for load. Honor Retry-After when present. When details.reason is model\_at\_capacity, every source is over a limit for more than five minutes: details.availableAt is when the first one has room again, so use another model until then. This is not the Mortera Cloud request cap.Honor Retry-After

429`mortera_cloud_rate_limited`Mortera Cloud limited this request. Free models are capped by default at 5 requests per minute per account. An admin can change the count, the window, and whether the cap is per account, per API key, or per IP, and can apply the same cap to every model. Honor Retry-After; x-ratelimit-limit, x-ratelimit-remaining, and x-ratelimit-reset carry the same window.Honor Retry-After

429 / 402`insufficient_quota`The balance cannot cover the input estimate and minimum output. Add funds, shorten the prompt, or lower max\_tokens before retrying.Add Funds or Change Allowed Mode

500`internal_error`An unexpected Mortera Cloud gateway failure occurred.Retry Same Body and Key

502`upstream_error`A Mortera Cloud routing attempt failed before the candidates completed every pass (timeout, drop, or unknown dispatch). Exhausting every round returns model\_unavailable instead.Retry Same Body and Key

| HTTP      | Code                            | Meaning                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              | Action                              |
| --------- | ------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------- |
| 400       | invalid\_request                | Malformed JSON body, invalid parameters, a malformed request control or cache header, or a malformed Idempotency-Key in a Mortera Cloud request. details.field names the field when one is at fault.                                                                                                                                                                                                                                                                                                                                                                                                                 | Fix Before Retrying                 |
| 400       | request\_rejected               | Every source refused this specific request while the model itself is healthy (an attachment, a tool definition, or content the model cannot accept), or the model's safety or copyright filter declined the prompt (details.reason is content\_policy, or no\_image\_returned when an image model gave no picture and no reason). You are not charged. Change the request before retrying.                                                                                                                                                                                                                           | Fix Before Retrying                 |
| 400       | context\_length\_exceeded       | The prompt does not fit the context window of any source serving the model (the providers decide, never an estimate). Each protocol gets its own standard error so coding tools compact the conversation and retry on their own: OpenAI-compatible routes return code context\_length\_exceeded ('This model's maximum context length is M tokens. However, your messages resulted in N tokens...'), /v1/messages returns Anthropic's invalid\_request\_error 'prompt is too long: N tokens > M maximum', and a streamed /v1/responses request ends with a response.failed event carrying context\_length\_exceeded. | Shorten or Compact the Conversation |
| 401       | unauthorized                    | The Mortera Cloud API key is missing, invalid, revoked, or unknown.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  | Fix Before Retrying                 |
| 403       | forbidden                       | The Mortera Cloud account is inactive, or the key is not permitted to use the requested model.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       | Fix Before Retrying                 |
| 403       | free\_model\_requires\_purchase | This free model unlocks after the account's first package purchase. Buy any package, then retry.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | Fix Before Retrying                 |
| 403       | spend\_cap\_reached             | The API key's own spend cap cannot cover this request. The account balance is untouched; raise or remove the key's cap in the panel, or use another key.                                                                                                                                                                                                                                                                                                                                                                                                                                                             | Raise or Remove the Key's Spend Cap |
| 404       | model\_not\_found               | The model id is absent from the Mortera Cloud catalog, inactive, retired, or admin-only.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             | Fix Before Retrying                 |
| 404       | not\_found                      | The path or method does not exist on Mortera Cloud - check the endpoint path against the reference table above.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | Fix Before Retrying                 |
| 409       | idempotency\_conflict           | This Idempotency-Key was already used at Mortera Cloud with a different request body.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                | Fix Before Retrying                 |
| 409       | request\_in\_progress           | An identical Idempotency-Key request is still in flight at Mortera Cloud and has not reached terminal state.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | Retry Same Body and Key             |
| 413       | request\_too\_large             | Every source of the model refused the request for its size, or the body passed the 128 MB transport ceiling; split or shrink the payload.                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | Fix Before Retrying                 |
| 421       | invalid\_host                   | The request's Host header is not an allowed API host - use https://mortera.cloud.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    | Fix Before Retrying                 |
| 503 / 529 | model\_unavailable              | Mortera Cloud maintenance is active, or every eligible source failed: transient failures get a second pass of the chain, and a source that refused for good is not asked twice. The model is marked Degraded until a later request succeeds. A Retry-After of 5 seconds accompanies it.                                                                                                                                                                                                                                                                                                                              | Switch Model or Retry Later         |
| 429       | rate\_limited                   | Every eligible upstream source is temporarily refusing for load. Honor Retry-After when present. When details.reason is model\_at\_capacity, every source is over a limit for more than five minutes: details.availableAt is when the first one has room again, so use another model until then. This is not the Mortera Cloud request cap.                                                                                                                                                                                                                                                                          | Honor Retry-After                   |
| 429       | mortera\_cloud\_rate\_limited   | Mortera Cloud limited this request. Free models are capped by default at 5 requests per minute per account. An admin can change the count, the window, and whether the cap is per account, per API key, or per IP, and can apply the same cap to every model. Honor Retry-After; x-ratelimit-limit, x-ratelimit-remaining, and x-ratelimit-reset carry the same window.                                                                                                                                                                                                                                              | Honor Retry-After                   |
| 429 / 402 | insufficient\_quota             | The balance cannot cover the input estimate and minimum output. Add funds, shorten the prompt, or lower max\_tokens before retrying.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | Add Funds or Change Allowed Mode    |
| 500       | internal\_error                 | An unexpected Mortera Cloud gateway failure occurred.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                | Retry Same Body and Key             |
| 502       | upstream\_error                 | A Mortera Cloud routing attempt failed before the candidates completed every pass (timeout, drop, or unknown dispatch). Exhausting every round returns model\_unavailable instead.                                                                                                                                                                                                                                                                                                                                                                                                                                   | Retry Same Body and Key             |

A provider-side customer error can retain its HTTP status while using code invalid\_request and details.upstreamStatus. Do not retry it unchanged.

invalid\_host is an edge guard that fires before authentication when a request's Host header is not an allowed API host. A correctly configured client pointed at https://mortera.cloud should never see it.

Section 22

## Production Security Practices

Mortera Cloud authenticates every public model route by hashing the presented key. Keys are stored encrypted at rest so they stay copyable; your application is still responsible for secret handling and prompt-data policy.

* Keep keys on trusted servers. Never expose them in browser bundles, mobile binaries, screenshots, or public repositories.
* Redact Authorization, x-api-key, and full mrt- key values from logs and support reports.
* Use separate keys per environment or integration. Rotate immediately after suspected exposure and revoke the old key.
* Limit each key to only the models it needs.
* Use only https://mortera.cloud for API requests in production and reject invalid TLS certificates.
* Prompt content and required request metadata are sent to the selected third-party AI provider. Do not submit data you are not authorized to process.

Section 23

## Coding Tool Integrations

Any coding tool that speaks the OpenAI Chat Completions or Anthropic Messages protocol works against Mortera Cloud directly: point it at the Mortera Cloud base URL, paste a Mortera Cloud key, and pick a model id from /v1/models. No proxy or shim is required.

Idempotency Is Handled For You - Never Pin One Fixed Key

Mortera Cloud's generation routes treat Idempotency-Key as optional: when a client omits it, the gateway generates a unique key server-side, which is why every tool below works out of the box. Clients that can rotate the key per logical request (most SDKs and agents do) additionally get retry deduplication for free. The one anti-pattern is a client that attaches the same fixed key to every distinct prompt - that triggers 409 idempotency\_conflict after the first prompt.

Claude CodeAnthropic MessagesShell environment variables

Cline / Roo CodeOpenAI Chat CompletionsVS Code extension settings

CursorOpenAI Chat CompletionsCursor Settings - Models

ContinueOpenAI Chat Completions\~/.continue/config.yaml

Codex CLIOpenAI Responses API (wire\_api = 'responses')\~/.codex/config.toml

OpenCodeOpenAI Chat Completionsopencode.json (project root)

Kilo CodeOpenAI Chat CompletionsVS Code extension settings

| Client                     | Protocol                                       | Configured In                |
| -------------------------- | ---------------------------------------------- | ---------------------------- |
| Claude Code | Anthropic Messages                             | Shell environment variables  |
| Cline / Roo Code | OpenAI Chat Completions                        | VS Code extension settings   |
| Cursor          | OpenAI Chat Completions                        | Cursor Settings - Models     |
| Continue      | OpenAI Chat Completions                        | \~/.continue/config.yaml     |
| Codex CLI     | OpenAI Responses API (wire\_api = 'responses') | \~/.codex/config.toml        |
| OpenCode      | OpenAI Chat Completions                        | opencode.json (project root) |
| Kilo Code         | OpenAI Chat Completions                        | VS Code extension settings   |

### Claude Code

Shell environment variables

1. Point Claude Code at Mortera Cloud by exporting ANTHROPIC\_BASE\_URL=https://mortera.cloud and authenticating with a Mortera Cloud key through ANTHROPIC\_AUTH\_TOKEN.
2. Optionally pin the main model with ANTHROPIC\_MODEL and the lightweight background model with ANTHROPIC\_DEFAULT\_HAIKU\_MODEL - any id from /v1/models works, not just Claude models.
3. Start a new terminal so the variables are loaded, then run claude inside your project.

shell

```
# ~/.zshrc or ~/.bashrc - Mortera Cloud keys come from the panelexport ANTHROPIC_BASE_URL="https://mortera.cloud"export ANTHROPIC_AUTH_TOKEN="mrt-..."export ANTHROPIC_MODEL="claude-opus-5"export ANTHROPIC_DEFAULT_HAIKU_MODEL="deepseek-v4-flash" claude
```

Requires Node.js 18+ (the Claude Code runtime). Requests land on Mortera Cloud's /v1/messages route and bill exactly like a direct API call.

### Cline / Roo Code

VS Code extension settings

1. Open the extension settings and set API Provider to OpenAI Compatible.
2. Set Base URL to https://mortera.cloud/v1, paste your mrt- key, and enter a model id such as claude-opus-5.
3. Save, then start a task - streaming and tool use are relayed as-is.

Cline and Roo Code are configured identically; both are listed here because their settings screens differ slightly.

### Cursor

Cursor Settings - Models

1. Open Cursor Settings - Models, scroll to the OpenAI API Key section, and paste your Mortera Cloud key.
2. Enable Override OpenAI Base URL and enter https://mortera.cloud/v1.
3. Add the Mortera Cloud model ids you want (for example claude-opus-5) under Custom Models and enable them.

Custom models power Chat, Cmd+K, and manual model selection. Cursor's Tab completion and some background agent features always run on Cursor's own infrastructure and are not billed through Mortera Cloud.

### Continue

\~/.continue/config.yaml

1. Add the two models below to your Continue config - one for chat and edits, one inexpensive model for autocomplete.
2. Reference your Mortera Cloud key through Continue's secrets syntax so the key never lands in the file.
3. Reload the Continue extension; the models appear in the model picker immediately.

config.yaml

```
# ~/.continue/config.yamlname: Mortera Cloud Assistantversion: 1.0.0models:  - name: Mortera Cloud Chat    provider: openai    model: claude-opus-5    apiBase: https://mortera.cloud/v1    apiKey: ${{ secrets.MORTERA_CLOUD_API_KEY }}    roles: [chat, edit, apply]  - name: Mortera Cloud Autocomplete    provider: openai    model: deepseek-v4-flash    apiBase: https://mortera.cloud/v1    apiKey: ${{ secrets.MORTERA_CLOUD_API_KEY }}    roles: [autocomplete]
```

Roles control where each entry is offered: chat, edit, and apply for the main model, autocomplete for the fast one.

### Codex CLI

\~/.codex/config.toml

1. Export your Mortera Cloud key as MORTERA\_CLOUD\_API\_KEY in your shell profile.
2. Register Mortera Cloud as a model provider in \~/.codex/config.toml with wire\_api = 'responses' - Mortera Cloud serves the OpenAI Chat Completions and Responses API surfaces; Codex uses Responses.
3. Run Codex CLI in your project; prompts are sent to the model you pinned (gpt-5.6-sol below).

config.toml

```
# ~/.codex/config.tomlmodel = "gpt-5.6-sol"model_provider = "mortera-cloud" [model_providers.mortera-cloud]name = "Mortera Cloud"base_url = "https://mortera.cloud/v1"env_key = "MORTERA_CLOUD_API_KEY"wire_api = "responses"
```

Because Codex CLI drives coding-agent loops, watch consumption in the panel: long sessions with large context windows burn tokens (and therefore balance) faster than single-shot requests.

### OpenCode

opencode.json (project root)

1. Create an opencode.json in your project root that registers Mortera Cloud as an OpenAI-compatible provider.
2. The apiKey field reads MORTERA\_CLOUD\_API\_KEY from your environment, so the key stays out of the repository.
3. List the model ids you want in the picker, then start opencode.

opencode.json

```
// opencode.json (project root){  "$schema": "https://opencode.ai/config.json",  "provider": {    "morteraCloud": {      "npm": "@ai-sdk/openai-compatible",      "name": "Mortera Cloud",      "options": {        "baseURL": "https://mortera.cloud/v1",        "apiKey": "{env:MORTERA_CLOUD_API_KEY}"      },      "models": {        "claude-opus-5": { "name": "Claude Opus 5 (Mortera Cloud)" },        "gpt-5.6-sol": { "name": "GPT-5.6 Sol (Mortera Cloud)" }      }    }  }}
```

The npm field must stay @ai-sdk/openai-compatible - that is the adapter OpenCode uses to speak the plain Chat Completions protocol.

### Kilo Code

VS Code extension settings

1. Open the Kilo Code panel settings and set API Provider to OpenAI Compatible.
2. Fill in Base URL https://mortera.cloud/v1, your Mortera Cloud key, and a model id from /v1/models.
3. Save the profile and start a task.

Kilo Code is a Cline fork, so the configuration matches Cline's and the same profile works in both.

Three Checks When a Tool Misbehaves

* Model ids are Mortera Cloud catalog ids, not upstream vendor spellings - list them with GET /v1/models. A wrong id returns 404 model\_not\_found.
* Generation needs funds: an active balance that covers the model. Without one you get 429 insufficient\_quota on OpenAI-shaped routes or 402 on /v1/messages.
* If you ever set Idempotency-Key yourself, it must be unique per logical request and reused across its retries - never one constant value.

Section 24

## Troubleshooting

Every message code the API can answer with is listed with its meaning and retry behavior in the Errors section above. If a response still does not match any of them, the checks below cover the usual causes.

### Before You Contact Support

* Use https://mortera.cloud/v1 as the base URL for OpenAI-compatible clients and https://mortera.cloud for Anthropic-compatible clients.
* Use an exact visible id from GET /v1/models; a vendor spelling answers 404 model\_not\_found.
* Confirm the key has funds and no spend cap blocking the request.
* If a stream stopped, read finish\_reason or the terminal error event; never reconnect a completed stream with the same Idempotency-Key.

Use the API Key Checker at </checker> to verify a key authenticates and see its allowed models, without spending a request or touching your prompt content.

Section 25

## Contact Support

For account, billing, or gateway incidents, open a support ticket from the panel. Include the request-id so the exact request can be found.

Include the incident time, request-id, endpoint, model id, HTTP status, error code, and Idempotency-Key. Never include your full API key or sensitive prompt content.

[Open a Support Ticket](https://panel.mortera.cloud/support)

Request Contract

Production Host

mortera.cloud

Authentication

Bearer / x-api-key

Idempotency

POST /v1/\*