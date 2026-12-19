# AI label database

Version: 2026-12-19. Code: `data/AiSource.kt` (`AI_LABEL_DB_VERSION`).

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
