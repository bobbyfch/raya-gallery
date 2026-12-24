package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RayaSettingsTest {

    @Test
    fun `encode decode round trip mempertahankan semua field`() {
        val original = RayaSettings(
            language = LanguageMode.Indonesia,
            albumColumns = 4,
            thumbCornerDp = 18,
            thumbSpacingDp = 9,
            dateHeader = DateHeaderStyle.Ringkas,
            stackBursts = true,
            stackSimilarPhotos = true,
            bottomBarOrder = moveTab(DEFAULT_TAB_ORDER, RayaTab.Tools, 0),
            gridLayout = GridLayoutMode.Mosaic,
            hideMomentScreenshots = true,
            hideMomentDownloads = true,
            badgeDuration = false,
            badgeVideoQuality = false,
            badgeAlbumApp = false,
            badgeAi = false,
            badgeFavorite = false,
            badgeFormat = true,
            bottomBarLabels = false,
            showMotif = false,
            fontScale = 1.2f,
            customAccentArgb = 0xFFB03A5B,
            highContrast = true,
            largeTouchTargets = true,
            motion = MotionMode.Mati,
            haptics = false,
            hapticIntensity = 3,
            swipeBetweenTabs = false,
            swipeDownSensitivity = 1.5f,
            doubleTapAction = DoubleTapAction.Favorit,
            slideshowSeconds = 9,
            slideshowStyle = SlideshowStyle.PhotoPrints,
            showFilmstrip = false,
            infoPanelDefault = true,
            maxZoom = 9f,
            autoplayVideo = false,
            resumeVideos = true,
            loopVideo = true,
            muteVideoStart = true,
            autoPip = false,
            seekStepSeconds = 30,
            gestureVolume = false,
            gestureBrightness = false,
            keepScreenOnVideo = false,
            stripGps = false,
            stripDeviceExif = false,
            stripXmpIptc = false,
            stripAiLabel = false,
            stripFileName = false,
            amanPlusMaxSide = 1280,
            amanPlusQuality = 60,
            amanPlusFormat = ShareFormat.WebP,
            warnShareOriginalGps = false,
            appLock = true,
            galleryLockMethod = GalleryLockMethod.RayaPin,
            photoHdr = false,
            smartEditorSuggestions = false,
            autoLockMinutes = -1,
            blockScreenshotVault = false,
            blockScreenshotApp = true,
            hideHiddenFromSearch = false,
            showSmartAlbums = false,
            showMemoryShortcut = false,
            trashShowDaysLeft = false,
            confirmPermanentDelete = false,
            groupByMonthPinchOut = false,
            saveSearchHistory = false,
            fuzzySearch = false,
            thumbCacheLimitMb = 512,
        )
        assertEquals(original, RayaSettings.deserialize(original.serialize()))
        assertEquals(original, RayaSettings.fromMap(original.toMap()))
    }

    @Test
    fun videoAndAlbumBadgesDefaultExportResetAndRestore() {
        val defaults = RayaSettings.fromMap(emptyMap())
        assertTrue(defaults.badgeVideoQuality)
        assertTrue(defaults.badgeAlbumApp)
        val off = defaults.copy(badgeVideoQuality = false, badgeAlbumApp = false)
        assertEquals(off, RayaSettings.deserialize(off.serialize()))
        assertEquals(off, RayaSettings.parseExport(off.toJson())!!.settingsWithBadgeFallback(defaults))
        val legacy = RayaSettings.parseExport(FlatJson.encode(mapOf("badgeDuration" to "true")))!!
        val restored = legacy.settingsWithBadgeFallback(off)
        assertFalse(restored.badgeVideoQuality)
        assertFalse(restored.badgeAlbumApp)
        val reset = off.resetSection(SettingsSection.Tampilan)
        assertTrue(reset.badgeVideoQuality)
        assertTrue(reset.badgeAlbumApp)
    }

    @Test
    fun retiredChromePreferenceIsIgnoredWithoutChangingOtherPreferences() {
        for (legacy in listOf("Auto", "Liquid", "Solid", "unknown")) {
            val raw = mapOf("galleryGlassMode" to legacy, "albumColumns" to "4", "badgeAi" to "false")
            val expected = RayaSettings(albumColumns = 4, badgeAi = false)
            val parsed = RayaSettings.fromMap(raw)
            assertEquals(expected, parsed)
            assertEquals(expected, RayaSettings.deserialize(raw.entries.joinToString("\n") { "${it.key}=${it.value}" }))
            assertEquals(expected, RayaSettings.parseExport(FlatJson.encode(raw))!!.settings)
            assertFalse(parsed.toMap().containsKey("galleryGlassMode"))
            assertFalse(parsed.toJson().contains("galleryGlassMode"))
            assertEquals(expected, RayaSettings.deserialize(parsed.serialize()))
        }
        // A file containing only an obsolete setting must not silently reset all preferences.
        assertEquals(null, RayaSettings.parseExport(FlatJson.encode(mapOf("galleryGlassMode" to "Liquid"))))
    }

    @Test
    fun autoplayRequiresAnExplicitNewOptIn() {
        assertFalse(RayaSettings.fromMap(mapOf("autoplayVideo" to "true")).autoplayVideo)
        assertFalse(RayaSettings.fromMap(mapOf("autoplayVideoEnabledV2" to "invalid")).autoplayVideo)
        val enabled = RayaSettings(autoplayVideo = true)
        assertTrue(RayaSettings.deserialize(enabled.serialize()).autoplayVideo)
        assertTrue(RayaSettings.parseExport(enabled.toJson())!!.settings.autoplayVideo)
        assertFalse(enabled.resetSection(SettingsSection.Viewer).autoplayVideo)
    }

    @Test
    fun stackSettingsResetWithOrganize() {
        val settings = RayaSettings(stackBursts = true, stackSimilarPhotos = true)
        assertTrue(settings.resetSection(SettingsSection.Tampilan).stackBursts)
        val reset = settings.resetSection(SettingsSection.Organisasi)
        assertFalse(reset.stackBursts)
        assertFalse(reset.stackSimilarPhotos)
    }

    @Test
    fun `deserialize kosong atau rusak kembali ke bawaan`() {
        assertEquals(RayaSettings(), RayaSettings.deserialize(null))
        assertEquals(RayaSettings(), RayaSettings.deserialize(""))
        assertEquals(RayaSettings(), RayaSettings.deserialize("bukan key value\n===\n"))
    }

    @Test
    fun `fromMap menjepit nilai di luar rentang dan menolak NaN`() {
        val s = RayaSettings.fromMap(
            mapOf(
                "albumColumns" to "99",
                "thumbCornerDp" to "-5",
                "thumbSpacingDp" to "100",
                "fontScale" to "NaN",
                "swipeDownSensitivity" to "Infinity",
                "maxZoom" to "100",
                "seekStepSeconds" to "7",
                "amanPlusQuality" to "3",
                "thumbCacheLimitMb" to "99999",
                "customAccentArgb" to "4013371",
                "dateHeader" to "Ngawur",
                "badgeGps" to "iya",
            ),
        )
        assertEquals(5, s.albumColumns)
        assertEquals(0, s.thumbCornerDp)
        assertEquals(16, s.thumbSpacingDp)
        assertEquals(1f, s.fontScale)
        assertEquals(1f, s.swipeDownSensitivity)
        assertEquals(12f, s.maxZoom)
        assertEquals(10, s.seekStepSeconds)
        assertEquals(40, s.amanPlusQuality)
        assertEquals(2048, s.thumbCacheLimitMb)
        // Alpha dipaksa opaque supaya aksen tidak transparan tak terlihat.
        assertEquals(0xFF000000L, s.customAccentArgb and 0xFF000000L)
        assertEquals(DateHeaderStyle.Lengkap, s.dateHeader)
        assertFalse(s.toMap().containsKey("badgeGps"))
    }

    @Test
    fun `legacy GPS thumbnail preference is discarded without resetting other preferences`() {
        for (legacy in listOf("true", "false", "iya")) {
            val settings = RayaSettings.fromMap(mapOf("badgeGps" to legacy, "badgeAi" to "false", "albumColumns" to "4"))
            assertFalse(settings.badgeAi)
            assertEquals(4, settings.albumColumns)
            assertFalse(settings.toMap().containsKey("badgeGps"))
        }
    }

    @Test
    fun `ekspor impor JSON round trip termasuk preferensi tingkat atas`() {
        val settings = RayaSettings(thumbCornerDp = 12, badgeFormat = true, fontScale = 0.9f)
        val json = settings.toJson(
            themeMode = ThemeMode.Amoled,
            accentMode = AccentMode.Kustom,
            columns = 5,
            shareMode = ShareMode.AmanPlus,
        )
        val parsed = RayaSettings.parseExport(json)
        assertEquals(settings, parsed?.settings)
        assertEquals(ThemeMode.Amoled, parsed?.themeMode)
        assertEquals(AccentMode.Kustom, parsed?.accentMode)
        assertEquals(5, parsed?.columns)
        assertEquals(ShareMode.AmanPlus, parsed?.shareMode)
        assertEquals(settings, RayaSettings.fromJson(json))
    }

    @Test
    fun `settings export excludes gallery lock controls and privacy reset preserves them`() {
        val original = RayaSettings(
            appLock = true, galleryLockMethod = GalleryLockMethod.RayaPin, autoLockMinutes = -1,
        )
        val json = original.toJson()
        assertFalse(json.contains("appLock"))
        assertFalse(json.contains("galleryLockMethod"))
        assertFalse(json.contains("autoLockMinutes"))
        val reset = original.resetSection(SettingsSection.Privasi)
        assertTrue(reset.appLock)
        assertEquals(GalleryLockMethod.RayaPin, reset.galleryLockMethod)
        assertEquals(-1, reset.autoLockMinutes)
    }

    @Test
    fun `impor file lama tanpa preferensi tingkat atas tetap bisa`() {
        val parsed = RayaSettings.parseExport(
            """{"_app":"Raya Gallery","_kind":"pengaturan","thumbCornerDp":"7"}""",
        )
        assertEquals(7, parsed?.settings?.thumbCornerDp)
        assertNull(parsed?.themeMode)
        assertNull(parsed?.columns)
    }

    @Test
    fun `impor menerima nilai angka dan boolean bukan string`() {
        val parsed = RayaSettings.parseExport(
            """{"_kind":"pengaturan","amanPlusQuality":70,"badgeAi":false}""",
        )
        assertEquals(70, parsed?.settings?.amanPlusQuality)
        assertFalse(parsed?.settings?.badgeAi ?: true)
    }

    @Test
    fun `impor menolak JSON sembarang dan yang rusak`() {
        assertNull(RayaSettings.parseExport("""{"nama":"budi","umur":30}"""))
        assertNull(RayaSettings.parseExport("{}"))
        assertNull(RayaSettings.parseExport("bukan json"))
        assertNull(RayaSettings.parseExport("""{"_kind":"pengaturan","""))
        assertNull(RayaSettings.parseExport("""[1,2,3]"""))
    }

    @Test
    fun `reset per bagian hanya mengembalikan bagian itu`() {
        val changed = RayaSettings(
            thumbCornerDp = 20,
            fontScale = 1.3f,
            slideshowSeconds = 12,
            slideshowStyle = SlideshowStyle.Dissolve,
            stripGps = false,
            thumbCacheLimitMb = 1024,
        )
        val tampilan = changed.resetSection(SettingsSection.Tampilan)
        assertEquals(RayaSettings().thumbCornerDp, tampilan.thumbCornerDp)
        assertEquals(1.3f, tampilan.fontScale)
        assertEquals(12, tampilan.slideshowSeconds)
        assertEquals(SlideshowStyle.Dissolve, tampilan.slideshowStyle)
        assertEquals(SlideshowStyle.GentlePan, changed.resetSection(SettingsSection.Gerak).slideshowStyle)
        assertFalse(tampilan.stripGps)
        assertEquals(1024, tampilan.thumbCacheLimitMb)

        val privasi = changed.resetSection(SettingsSection.Privasi)
        assertTrue(privasi.stripGps)
        assertEquals(20, privasi.thumbCornerDp)

        val penyimpanan = changed.resetSection(SettingsSection.Penyimpanan)
        assertEquals(256, penyimpanan.thumbCacheLimitMb)
        assertEquals(20, penyimpanan.thumbCornerDp)
    }

    @Test
    fun `reset aksesibilitas tidak mengubah tampilan atau gerak`() {
        val defaults = RayaSettings()
        val changed = defaults.copy(
            fontScale = 1.3f,
            highContrast = true,
            largeTouchTargets = true,
            thumbCornerDp = 20,
            slideshowSeconds = 12,
        )
        assertEquals(changed.copy(
            fontScale = defaults.fontScale,
            highContrast = defaults.highContrast,
            largeTouchTargets = defaults.largeTouchTargets,
        ), changed.resetSection(SettingsSection.Aksesibilitas))
        val appearance = changed.resetSection(SettingsSection.Tampilan)
        assertEquals(1.3f, appearance.fontScale)
        assertTrue(appearance.highContrast)
        assertTrue(appearance.largeTouchTargets)
    }

    @Test
    fun `reset pembaruan tidak mengubah preferensi lain`() {
        val defaults = RayaSettings()
        val changed = defaults.copy(
            updateChannel = UpdateChannel.Release,
            updateAutoCheck = false,
            thumbCornerDp = 20,
            stripGps = false,
        )
        val reset = changed.resetSection(SettingsSection.Pembaruan)
        assertEquals(
            changed.copy(updateChannel = defaults.updateChannel, updateAutoCheck = defaults.updateAutoCheck),
            reset,
        )
    }

    @Test
    fun `trash policy defaults safely and survives backup round trip`() {
        val legacy = RayaSettings.fromMap(mapOf("confirmPermanentDelete" to "false"))
        assertEquals(DeleteBehavior.AndroidTrash, legacy.deleteBehavior)
        assertTrue(legacy.confirmMoveToTrash)
        val skip = legacy.withSkipTrashPrompt(true)
        assertTrue(skip.skipTrashPrompt)
        assertEquals(skip, RayaSettings.fromMap(skip.toMap()))
        val updated = skip.withDeleteBehavior(DeleteBehavior.Permanent)
        assertFalse(updated.skipTrashPrompt)
        assertTrue(updated.confirmMoveToTrash)
        assertEquals(updated, RayaSettings.fromMap(updated.toMap()))
        assertFalse(updated.withDeleteBehavior(DeleteBehavior.AndroidTrash).skipTrashPrompt)
        assertFalse(updated.withSkipTrashPrompt(true).skipTrashPrompt)
        val inconsistentBackup = RayaSettings.fromMap(mapOf(
            "deleteBehavior" to "Permanent", "confirmMoveToTrash" to "false",
        ))
        assertTrue(inconsistentBackup.confirmMoveToTrash)
        assertFalse(inconsistentBackup.withDeleteBehavior(DeleteBehavior.AndroidTrash).skipTrashPrompt)
        assertEquals(DeleteBehavior.AndroidTrash, RayaSettings.fromMap(mapOf("deleteBehavior" to "LegacyUnknown")).deleteBehavior)
        val reset = updated.resetSection(SettingsSection.Sampah)
        assertTrue(reset.confirmMoveToTrash)
        assertEquals(DeleteBehavior.AndroidTrash, reset.deleteBehavior)
    }

    @Test
    fun `semua field yang boleh direset tercakup tepat satu bagian reset`() {
        val allKeys = RayaSettings().toMap().keys
        val protectedKeys = setOf("appLock", "galleryLockMethod", "autoLockMinutes")
        assertTrue(allKeys.containsAll(protectedKeys))
        val resettableKeys = allKeys - protectedKeys
        val sectionKeys = SettingsSection.entries.flatMap { it.keys }
        assertEquals("Setiap preferensi yang boleh direset harus punya bagian reset", resettableKeys, sectionKeys.toSet())
        assertEquals("Setiap preferensi hanya boleh di satu bagian reset", resettableKeys.size, sectionKeys.size)
    }

    @Test
    fun `mapping tema gelap dan seed aksen`() {
        assertTrue(isDarkTheme(ThemeMode.Sistem, systemDark = true))
        assertFalse(isDarkTheme(ThemeMode.Sistem, systemDark = false))
        assertFalse(isDarkTheme(ThemeMode.Terang, systemDark = true))
        assertTrue(isDarkTheme(ThemeMode.Gelap, systemDark = false))
        assertTrue(isDarkTheme(ThemeMode.Amoled, systemDark = false))

        assertNull(accentSeedArgb(AccentMode.MaterialYou, 0xFF112233))
        assertNull(accentSeedArgb(AccentMode.MaterialYou, 0xFF112233))
        assertEquals(AccentMode.Samudra, RayaPrefs().accentMode)
        assertEquals(0xFF2948B8, accentSeedArgb(AccentMode.Samudra, 0L))
        assertEquals(AccentMode.Samudra, AccentMode.fromStored("Limaraya"))
        assertEquals(AccentMode.Delima, AccentMode.fromStored("Burgundy"))
        assertEquals(AccentMode.Senja, AccentMode.fromStored("Oranye"))
        assertEquals(0xFFA02C3E, accentSeedArgb(AccentMode.Delima, 0L))
        assertEquals(0xFF112233, accentSeedArgb(AccentMode.Kustom, 0x00112233))
    }

    @Test
    fun `mapping mosaic dan mode bagikan bawaan`() {
        assertEquals(MosaicShape.Tall, mosaicShape(700, 1000, false))
        assertEquals(MosaicShape.Wide, mosaicShape(1500, 1000, false))
        assertEquals(MosaicShape.Standard, mosaicShape(1000, 1000, false))
        assertEquals(MosaicShape.Ordinary, mosaicShape(750, 1000, true))
        assertEquals(ShareMode.Aman, RayaPrefs().shareMode)
        assertEquals(3, RayaPrefs().columns)
        assertEquals(ShareFormat.Jpeg, RayaSettings().amanPlusFormat)
    }
}
