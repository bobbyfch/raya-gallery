# AI label database

Version: 2026-12-29. Code: `data/AiSource.kt` (`AI_LABEL_DB_VERSION`).

## What detail labels mean

The detail sheet reports the kind of evidence instead of a confidence score.
A bare Meta signer does not identify a generative tool. IPTC [pure algorithmic
media](https://cv.iptc.org/newscodes/digitalsourcetype/) uses no sampled training
data. This value alone must not trigger a badge. Changing the rules invalidates
cached badge observations and AI collections through AI_LABEL_DB_VERSION.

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

Model aliases refreshed from current official catalogs: Meta Muse Image 1/2 and Muse Video 2, ByteDance Seedream 5.5 / Seedance 2.6 (including Dola/Dreamina API IDs), Google Gemini Omni / Nano Banana 3, OpenAI GPT Image 2.6, FLUX.2, Wan 3, Qwen Image 3, MiniMax H3, PixVerse V7, Vidu Q4, LTX 2.5, MAI Image, Higgsfield Soul Cinema, Krea and Z-Image. Existing families remain supported. This is a declared-name catalog, not a claim that every vendor embeds metadata or every model export was tested.

Sources: [Meta Model API](https://dev.meta.ai/docs/media-generation), [BytePlus release notes](https://docs.byteplus.com/en/docs/modelark/model-release-announcement), [Seedream 5.5](https://seed.bytedance.com/en/seedream5_5/), [Google Omni and C2PA](https://deepmind.google/models/gemini-omni/), [Nano Banana 3](https://deepmind.google/models/model-cards/nano-banana-3/), [OpenAI Images 2.6](https://deploymentsafety.openai.com/chatgpt-images-2-6/introduction), [fal model releases](https://fal.ai/changelog), [FLUX.2](https://docs.bfl.ai/flux_2/flux2_overview), [Higgsfield Soul Cinema](https://higgsfield.ai/soul-cinema).

GB 45438-2025 Annex E AIGC metadata: a bounded complete object with Label, ContentProducer and ProduceID is recognized. Label 1 is a declaration; 2/3 are possible/suspected, not affirmative. Opaque provider IDs are never guessed. [Official standard](https://openstd.samr.gov.cn/bzgk/std/newGbInfo?hcno=F32EA2A561F1886CD8D606513512D547), [Annex E text](https://www.tc260.org.cn/zgwabwtzggfile/1742009439794081593/1742009439794081593.pdf#page=17). SynthID is also used by OpenAI and other partners, so its name alone does not identify Google; Content Seal is not detected from pixels. The detail UI shows the provider/model, with a high/medium/low confidence label for readable declarations and hints, rather than technical evidence by default. Credentials alone are not an AI classification. Privacy disclosure explains the file-info basis. Unknown or future names can be displayed only from an explicit AI system/model field, not invented by the catalog.

Recognized sources: OpenAI (ChatGPT/DALL·E/GPT Image/Sora), Google
(Gemini/Imagen/Nano Banana/SynthID), Veo, Midjourney, Adobe Firefly,
Stable Diffusion (+AUTOMATIC1111/InvokeAI), ComfyUI, xAI Grok,
Meta AI, Seedream / Seedance / Dreamina (ByteDance), Muse (Meta AI), Flux (Black Forest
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
   token, low = filename or possible AI declaration. All confidence levels
   can show the same neutral **AI** thumbnail badge; provider/model and
   confidence stay in details. Plain Content Credentials alone are not AI.
   Recognized complete JSON model identifiers retain their actual model name
   as a low-confidence hint; filename-only evidence never invents a model.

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

## Editing and export tools (detail only)

Read explicit EXIF software, XMP CreatorTool and dated XMP history actions, complete PNG Software text chunks (with CRC), embedded C2PA app-name markers, the bounded MP4/MOV encoder atom and Matroska/WebM Info writing/muxing application fields. Names are open-ended: Photoshop, Lightroom, Capture One, Affinity, GIMP, Snapseed, VSCO, Dazz Cam, CapCut, Premiere Pro, After Effects, DaVinci Resolve, Final Cut Pro, VN, InShot, Canva, Picsart, Photopea, Darktable, RawTherapee, Blender, FFmpeg and newer software can all be shown when their names are actually present in these fields. Creator or encoder names do not establish that pixels were edited; create/edit/process/save actions remain distinct. No thumbnail software badges; no additional media reads on scrolling. The bounded parser does not authenticate C2PA or guarantee recovery of stripped fields, arbitrary proprietary containers, sidecars or invisible watermarks.

References: [Adobe ResourceEvent](https://developer.adobe.com/xmp/docs/xmp-namespaces/xmp-data-types/resource-event/), [Adobe XMP CreatorTool](https://developer.adobe.com/xmp/docs/xmp-namespaces/xmp/), [PNG standard](https://www.w3.org/TR/png-3/), [QuickTime encoder field](https://exiftool.org/TagNames/QuickTime.html), [Matroska elements](https://www.matroska.org/technical/elements.html).
