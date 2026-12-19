# AI label database

Version: 2026-12-19. Code: `data/AiSource.kt` (`AI_LABEL_DB_VERSION`).

## What detail labels mean

| Display | Evidence |
| --- | --- |
| AI generated / edited | An explicit IPTC Digital Source Type, or the matching readable declaration in embedded Content Credentials. |
| Content Credentials | Embedded metadata found, without a readable AI action. A camera file can have credentials too. |
| AI label | AI-specific named fields or structured PNG generation workflow, without a usable generation/edit declaration. |
| Possible AI | Legacy raw-header or filename hint. No exact model is inferred from a filename. |

The detail view reads embedded XMP/IPTC fields, selected text claims in C2PA containers, PNG text metadata (bounded decompression for compressed chunks), existing EXIF tags, and a bounded trailing window for seekable video. It separates the model from the tool or label where the fields allow it. It does not show prompts. The grid stays compact and does not perform the detail scan. Nothing is uploaded.

This reader does not authenticate C2PA signatures, resolve remote manifests, detect invisible/visual watermarks, or read all containers/sidecars. The presence of a vendor string is not consent to use their logo. Use Raya’s source glyph and plain vendor names until an exact asset has documented permission for this app.

References: [IPTC photo metadata](https://www.iptc.org/std/photometadata/specification/IPTC-PhotoMetadata-2025.1.html), [IPTC Video Metadata Hub](https://iptc.org/std/videometadatahub/userguide/), [C2PA](https://spec.c2pa.org/specifications/specifications/2.5/specs/C2PA_Specification.html), [OpenAI provenance](https://help.openai.com/en/articles/8912793-provenance-signals-in-content-processed-by-openai-tools), [OpenAI brand](https://openai.com/brand/), [Gemini verification](https://support.google.com/gemini/answer/16722517).

## Grid and legacy hints

Recognized sources: OpenAI (ChatGPT/DALL·E/GPT Image/Sora), Google
(Gemini/Imagen/Nano Banana/SynthID), Veo, Midjourney, Adobe Firefly,
Stable Diffusion (+AUTOMATIC1111/InvokeAI), ComfyUI, xAI Grok,
Meta AI, Seedream/Seedance/Dreamina (ByteDance), Flux (Black Forest
Labs), Ideogram, Leonardo, Recraft, Runway, Kling (Kuaishou), Pika,
Luma, Hailuo (MiniMax), Wan, Hunyuan, Qwen Image, plus generic
IPTC/C2PA AI markers.

Precision rules (fix for "made with Seedream, labeled Grok"):

1. Provenance fields first: values after `claim_generator`,
   `CreatorTool`, `Software`, `generator`, `encoder`, `model` are
   scored above loose header matches.
2. Exact tokens with word boundaries; substrings rejected.
3. All candidates are scored; specific tokens outrank ambiguous
   words. Ambiguous words (grok, flux, kling, pika, runway, veo,
   wan, firefly, minimax, bytedance) need generator/model/AI
   context nearby.
4. Confidence: high = provenance field, medium = specific header
   token, low = file-name pattern only. The grid badge only shows
   for high/medium; low shows in details with its evidence.

Limits: this reads metadata markers only. It is not full C2PA
signature validation and cannot see visual watermarks. Files whose
metadata was stripped will not be labeled.

# File formats

Indexed: everything MediaStore classifies as image/video, plus by
MIME type JPEG XL, TIFF, SVG, DNG and common RAW (CR2/NEF/ARW),
MKV, WebM, MOV — these are often indexed as documents and used to
be invisible.

Decoding uses Android/Coil/Media3 built-ins: JPEG, PNG, WebP
(incl. animated), GIF (animated, autoplay+loop, setting in
Settings → Viewer), HEIC/HEIF and AVIF where the device codec
supports them, MP4/MOV/WebM/MKV video where the device codec
supports them. No native JXL/RAW decoder is bundled: it would add
megabytes for formats most phones cannot open either. JXL/TIFF/
SVG/DNG/RAW show an honest format tile and open in an external app
from the viewer instead of crashing or vanishing.
