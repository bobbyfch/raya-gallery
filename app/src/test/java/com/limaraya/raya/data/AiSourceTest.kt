package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiSourceTest {

    // --- OpenAI ---

    @Test
    fun `C2PA OpenAI dikenali`() {
        val hasil = detectAiSourceFromText(
            """{"claim_generator_info":[{"name":"OpenAI","version":"1.0"}],"c2pa.assertions":[]}"""
        )
        assertEquals(AiSource.OpenAI, hasil?.source)
        assertEquals("OpenAI", hasil?.displayName)
        assertEquals("OpenAI", hasil?.evidence)
    }

    @Test
    fun `ChatGPT dan DALL-E dikenali`() {
        assertEquals(
            AiSource.OpenAI,
            detectAiSourceFromText("<xmp:CreatorTool>ChatGPT</xmp:CreatorTool>")?.source,
        )
        val dalle = detectAiSourceFromText("<xmp:CreatorTool>DALL·E 3</xmp:CreatorTool>")
        assertEquals(AiSource.OpenAI, dalle?.source)
        assertEquals("DALL·E", dalle?.evidence)
        assertEquals(
            AiSource.OpenAI,
            detectAiSourceFromText("""{"model":"gpt-image-1"}""")?.source,
        )
    }

    @Test
    fun `Sora dengan konteks generator dikenali`() {
        val hasil = detectAiSourceFromText("<xmp:CreatorTool>Sora</xmp:CreatorTool>")
        assertEquals(AiSource.OpenAI, hasil?.source)
        assertEquals("Sora", hasil?.evidence)
        assertEquals(
            AiSource.OpenAI,
            detectAiSourceFromText("""{"model":"sora-2"}""")?.source,
        )
    }

    // --- Google ---

    @Test
    fun `Gemini tampil Gemini dan Imagen tampil Imagen`() {
        val gemini = detectAiSourceFromText(
            """{"claim_generator_info":[{"name":"Google Gemini"}]}"""
        )
        assertEquals(AiSource.Google, gemini?.source)
        assertEquals("Gemini", gemini?.displayName)

        val imagen = detectAiSourceFromText("""{"model":"imagen-3.0-generate-002"}""")
        assertEquals(AiSource.Google, imagen?.source)
        assertEquals("Imagen", imagen?.displayName)

        // Keduanya disebut: nama model yang lebih spesifik menang.
        val keduanya = detectAiSourceFromText(
            """{"name":"Google Gemini","model":"imagen-4.0-generate-001"}"""
        )
        assertEquals("Imagen", keduanya?.displayName)
    }

    @Test
    fun `SynthID alone is not evidence of provider`() {
        val synthid = detectAiSourceFromText("""{"watermark":"SynthID"}""")
        assertEquals(AiSource.Generic, synthid?.source)
        assertEquals("AI", synthid?.displayName)
        assertEquals("SynthID", synthid?.evidence)

        val generik = detectAiSourceFromText("<xmp:CreatorTool>Google AI</xmp:CreatorTool>")
        assertEquals(AiSource.Google, generik?.source)
        assertEquals("Google AI", generik?.displayName)
    }

    // --- Generator lain ---

    @Test
    fun `Midjourney dikenali`() {
        val hasil = detectAiSourceFromText(
            "<xmp:CreatorTool>Midjourney</xmp:CreatorTool>" +
                "<dc:description>kota hujan --ar 16:9 --v 6.1</dc:description>"
        )
        assertEquals(AiSource.Midjourney, hasil?.source)
        assertEquals("Midjourney", hasil?.displayName)
    }

    @Test
    fun `Adobe Firefly dikenali`() {
        val hasil = detectAiSourceFromText(
            """{"claim_generator_info":[{"name":"Adobe Firefly","version":"3.0"}]}"""
        )
        assertEquals(AiSource.AdobeFirefly, hasil?.source)
        assertEquals("Firefly", hasil?.displayName)
        assertEquals("Adobe Firefly", hasil?.evidence)
    }

    @Test
    fun `ComfyUI menang atas sebutan Stable Diffusion di workflow`() {
        val hasil = detectAiSourceFromText(
            """{"checkpoint":"stable diffusion xl","software":"ComfyUI",""" +
                """"prompt":{"3":{"class_type":"KSampler"}}}"""
        )
        assertEquals(AiSource.ComfyUI, hasil?.source)
        assertEquals("ComfyUI", hasil?.displayName)
    }

    @Test
    fun `Stable Diffusion dan AUTOMATIC1111 dikenali`() {
        val sd = detectAiSourceFromText(
            "kucing oranye, Steps: 20, Sampler: Euler a, CFG scale: 7, " +
                "Model: Stable Diffusion XL"
        )
        assertEquals(AiSource.StableDiffusion, sd?.source)
        assertEquals("Stable Diffusion", sd?.displayName)

        val a1111 = detectAiSourceFromText(
            "<xmp:CreatorTool>AUTOMATIC1111</xmp:CreatorTool>"
        )
        assertEquals(AiSource.StableDiffusion, a1111?.source)
        assertEquals("AUTOMATIC1111", a1111?.evidence)
    }

    @Test
    fun `Grok dan xAI dikenali`() {
        val grok = detectAiSourceFromText("<xmp:CreatorTool>Grok</xmp:CreatorTool>")
        assertEquals(AiSource.xAI, grok?.source)
        assertEquals("Grok", grok?.displayName)

        val xai = detectAiSourceFromText("""{"generator":"x.ai"}""")
        assertEquals(AiSource.xAI, xai?.source)
        assertEquals("xAI", xai?.evidence)
    }

    @Test
    fun `Meta AI dikenali dari frasa domain dan C2PA`() {
        val frasa = detectAiSourceFromText(
            "<dc:description>Imagine with Meta AI</dc:description>"
        )
        assertEquals(AiSource.MetaAI, frasa?.source)
        assertEquals("Meta AI", frasa?.displayName)

        assertEquals(
            AiSource.MetaAI,
            detectAiSourceFromText("""{"source":"https://www.meta.ai/imagine"}""")?.source,
        )

        val c2pa = detectAiSourceFromText(
            """{"claim_generator_info":[{"name":"Meta","version":"2.0"}],"c2pa.assertions":[]}"""
        )
        assertEquals(AiSource.MetaAI, c2pa?.source)
        assertEquals("Meta (C2PA)", c2pa?.evidence)
    }

    // --- Generik ---

    @Test
    fun `IPTC trainedAlgorithmicMedia generik`() {
        val hasil = detectAiSourceFromText(
            "<Iptc4xmpExt:DigitalSourceType>" +
                "http://cv.iptc.org/newscodes/digitalsourcetype/trainedAlgorithmicMedia" +
                "</Iptc4xmpExt:DigitalSourceType>"
        )
        assertEquals(AiSource.Generic, hasil?.source)
        assertEquals("AI", hasil?.displayName)
        assertEquals("trainedAlgorithmicMedia", hasil?.evidence)
    }

    @Test
    fun `IPTC composite dan algorithmicMedia generik`() {
        val composite = detectAiSourceFromText(
            "http://cv.iptc.org/newscodes/digitalsourcetype/" +
                "compositeWithTrainedAlgorithmicMedia"
        )
        assertEquals(AiSource.Generic, composite?.source)
        assertEquals("compositeWithTrainedAlgorithmicMedia", composite?.evidence)

        val algorithmic = detectAiSourceFromText(
            "http://cv.iptc.org/newscodes/digitalsourcetype/algorithmicMedia"
        )
        assertEquals(AiSource.Generic, algorithmic?.source)
    }

    @Test
    fun `C2PA tanpa nama generator generik`() {
        val hasil = detectAiSourceFromText(
            """{"claim_generator_info":[{"name":"Unknown Editor","version":"1.0"}],""" +
                """"c2pa.assertions":[{"label":"c2pa.actions"}]}"""
        )
        assertEquals(AiSource.Generic, hasil?.source)
        assertEquals("AI", hasil?.displayName)
        assertEquals("C2PA", hasil?.evidence)

        assertEquals(
            AiSource.Generic,
            detectAiSourceFromText("Content Credentials attached")?.source,
        )
    }

    // --- ByteArray ---

    @Test
    fun `deteksi dari byte header dan batas length`() {
        val header = byteArrayOf(-1, -40, -1, -32) +
            "<x:xmpmeta><xmp:CreatorTool>Midjourney</xmp:CreatorTool></x:xmpmeta>"
                .toByteArray(Charsets.UTF_8)
        assertEquals(AiSource.Midjourney, detectAiSource(header)?.source)
        // Penanda di luar batas length tidak ikut terbaca.
        assertNull(detectAiSource(header, length = 4))
        // Length melebihi ukuran array dijepit, bukan crash.
        assertEquals(AiSource.Midjourney, detectAiSource(header, length = 999_999)?.source)
    }

    @Test
    fun `DALL-E UTF-8 di byte header dikenali`() {
        val header = "CreatorTool: DALL·E 3".toByteArray(Charsets.UTF_8)
        val hasil = detectAiSource(header)
        assertEquals(AiSource.OpenAI, hasil?.source)
        assertEquals("DALL·E", hasil?.evidence)
    }

    @Test
    fun `case-insensitive dan input kosong`() {
        assertEquals(
            AiSource.Midjourney,
            detectAiSourceFromText("SOFTWARE: MIDJOURNEY")?.source,
        )
        assertNull(detectAiSourceFromText(""))
        assertNull(detectAiSource(ByteArray(0)))
    }

    // --- Negatif: anti false-positive foto kamera asli ---

    @Test
    fun `EXIF kamera biasa bukan AI`() {
        assertNull(
            detectAiSourceFromText(
                "Make: Canon, Model: Canon EOS R6 Mark II, " +
                    "LensModel: RF24-105mm F4 L, Software: Canon Firmware"
            )
        )
        assertNull(detectAiSourceFromText("Make: Sony, Model: ILCE-7M4, Software: ILCE-7M4 v3.00"))
        assertNull(detectAiSourceFromText("Make: Xiaomi, Model: POCO F6, Software: HyperOS"))
    }

    @Test
    fun `Photoshop dan Lightroom saja bukan AI`() {
        assertNull(
            detectAiSourceFromText(
                "<xmp:CreatorTool>Adobe Photoshop 26.0 (Windows)</xmp:CreatorTool>" +
                    "<xmp:CreatorTool>Adobe Lightroom Classic 14.0</xmp:CreatorTool>"
            )
        )
    }

    @Test
    fun `Google Pixel saja bukan AI`() {
        assertNull(
            detectAiSourceFromText("Make: Google, Model: Pixel 8 Pro, Software: HDR+ 1.0")
        )
    }

    @Test
    fun `meta saja bukan Meta AI`() {
        assertNull(
            detectAiSourceFromText(
                "<dc:title>Meta data liburan keluarga</dc:title>" +
                    "<dc:description>metamorfosis kupu-kupu di taman</dc:description>"
            )
        )
    }

    @Test
    fun `nama Sora tanpa konteks generator bukan AI`() {
        assertNull(
            detectAiSourceFromText(
                "<dc:description>Foto Sora tersenyum di pantai sore hari</dc:description>" +
                    "Make: Canon, LensModel: RF35mm"
            )
        )
        assertNull(detectAiSourceFromText("Foto Sora 2024 di Yogyakarta"))
    }

    @Test
    fun `substring mirip nama generator bukan AI`() {
        assertNull(
            detectAiSourceFromText(
                "<dc:description>Soraya, Asora, grokking, fireflies</dc:description>"
            )
        )
    }

    // --- Database 2026-12-19: Seedream tidak kalah Grok ---

    @Test
    fun `Seedream menang atas kata grok di prompt`() {
        val hasil = detectAiSourceFromText(
            """{"claim_generator_info":[{"name":"Seedream 4.0"}],
               "prompt":"a grok statue, ai generated look"}"""
        )
        assertEquals(AiSource.Seedream, hasil?.source)
        assertEquals(AiConfidence.Tinggi, hasil?.confidence)
    }

    @Test
    fun `Seedream polos di header dikenali`() {
        assertEquals(
            AiSource.Seedream,
            detectAiSourceFromText("<xmp:CreatorTool>Seedream</xmp:CreatorTool>")?.source,
        )
        assertEquals(
            AiSource.Seedream,
            detectAiSourceFromText("Software: Dreamina Seedream 3.0")?.source,
        )
    }

    @Test
    fun `grok tanpa konteks AI tidak dilabeli`() {
        assertNull(detectAiSourceFromText("<dc:description>Patung Grok di museum</dc:description>"))
        assertEquals(
            AiSource.xAI,
            detectAiSourceFromText("""{"model":"grok-4","generator":"xAI"}""")?.source,
        )
    }

    @Test
    fun `generator 2026 lain dikenali`() {
        val kasus = mapOf(
            """{"model":"flux.1-dev"}""" to AiSource.Flux,
            "<xmp:CreatorTool>Ideogram 3.0</xmp:CreatorTool>" to AiSource.Ideogram,
            """{"generator":"Leonardo.Ai"}""" to AiSource.Leonardo,
            """{"generator":"Recraft V3"}""" to AiSource.Recraft,
            """{"model":"kling 2.1","generator":"Kuaishou"}""" to AiSource.Kling,
            """{"model":"veo 3","generator":"Google"}""" to AiSource.Veo,
            """{"generator":"Hailuo AI"}""" to AiSource.Hailuo,
            """{"model":"hunyuan-video"}""" to AiSource.Hunyuan,
            """{"model":"qwen-image-edit"}""" to AiSource.Qwen,
            """{"model":"nano banana pro"}""" to AiSource.Google,
        )
        for ((text, source) in kasus) {
            assertEquals(text, source, detectAiSourceFromText(text)?.source)
        }
    }

    @Test
    fun `kata ambigu tanpa konteks tidak dilabeli`() {
        assertNull(detectAiSourceFromText("Sungai Flux di pegunungan, foto kamera"))
        assertNull(detectAiSourceFromText("Kling adalah nama kucing tetangga"))
        assertNull(detectAiSourceFromText("Runway bandara saat senja"))
    }

    @Test
    fun `nama file bukti lemah keyakinan rendah`() {
        val hasil = detectAiSourceFromFileName("seedream_20261219.png")
        assertEquals(AiSource.Seedream, hasil?.source)
        assertEquals(AiConfidence.Rendah, hasil?.confidence)
        assertNull(detectAiSourceFromFileName("IMG_20261219.jpg"))
    }

    @Test fun thumbnailIncludesLowConfidenceButNotPlainCredentials() {
        val low = AiDetection(AiSource.Generic, "AI", "AIGC metadata", AiConfidence.Rendah)
        assertEquals(low, thumbnailAiDetection(low, "IMG.jpg"))
        assertEquals(AiConfidence.Rendah, thumbnailAiDetection(null, "seedance_20261224.mp4")?.confidence)
        assertEquals(AiSource.OpenAI, thumbnailAiDetection(null, "ChatGPT_Image_20261224.png")?.source)
        val strong = AiDetection(AiSource.Google, "Gemini", "Nano Banana", AiConfidence.Tinggi)
        assertEquals(strong, thumbnailAiDetection(strong, "seedream.png"))
        assertNull(thumbnailAiDetection(AiDetection(AiSource.Generic, "AI", "Content Credentials"), "IMG.jpg"))
        assertNull(thumbnailAiDetection(null, "IMG_20261224.jpg"))
    }

    @Test fun latestDeclaredImageAndVideoFamilies() {
        val examples = mapOf(
            "muse-image-2.0" to AiSource.Muse, "muse-video-2.0" to AiSource.Muse,
            "dola-seedream-5-5-261028" to AiSource.Seedream, "dreamina-seedance-2-6-261215" to AiSource.Seedance,
            "bytedance/seedream/v5.5/text-to-image" to AiSource.Seedream,
            "bytedance/seedance-2.6/flash/image-to-video" to AiSource.Seedance,
            "gemini-omni-flash" to AiSource.Google, "nano banana 3" to AiSource.Google,
            "GPT Image 2.6 Sunburst" to AiSource.OpenAI, "flux.2-klein" to AiSource.Flux,
            "pixverse/v7/text-to-video" to AiSource.PixVerse, "vidu/q4" to AiSource.Vidu,
            "lightricks/ltx-2.5" to AiSource.Ltx, "MAI-Image-2.7" to AiSource.MicrosoftImage,
            "Krea 2 turbo" to AiSource.Krea, "Z-Image Turbo" to AiSource.ZImage,
            "Higgsfield Soul Cinema" to AiSource.Higgsfield, "alibaba/wan-3.0" to AiSource.Wan,
            "minimax/h3-max" to AiSource.Hailuo,
        )
        examples.forEach { (name, source) ->
            assertEquals(name, source, detectAiSourceFromText("""{"model":"$name"}""")?.source)
        }
    }

    @Test fun explicitModelOutranksCaptionAndExportTool() {
        assertEquals(AiSource.Muse, detectAiSourceFromText(
            """<rdf:Description xmp:CreatorTool="Adobe Firefly" iptc:AISystemUsed="Muse Image 2"/> <dc:description>Seedream style</dc:description>"""
        )?.source)
        assertEquals(AiSource.Seedance, detectAiSourceFromText(
            """{"model":"dreamina-seedance-2.6","description":"Seedream and Grok"}"""
        )?.source)
        assertNull(detectAiSourceFromText("The muse appeared in the painting"))
        assertNull(detectAiSourceFromText("A portrait inspired by Muse Image 2"))
    }

    @Test fun structuredAigcMetadataIsGenericAndDoesNotResolveOpaqueProvider() {
        val text = """{"AIGC":{"Label":"1","ContentProducer":"opaque-id","ProduceID":"p-id"}}"""
        assertEquals("1", aigcDeclaration(text))
        assertEquals(AiSource.Generic, detectAiSourceFromText(text)?.source)
        assertNull(aigcDeclaration("""{"AIGC":{"Label":"1"}}"""))
        assertEquals("2", aigcDeclaration(text.replace("1","2")))
        assertEquals(AiConfidence.Rendah, detectAiSourceFromText(text.replace("1","3"))?.confidence)
        assertEquals(AiConfidence.Rendah, detectAiSourceFromText(text.replace("1","2"))?.confidence)
        assertNull(aigcDeclaration("""{"AIGC":{"Label":"1","Label":"2","ContentProducer":"id","ProduceID":"p"}}"""))
    }
}
