package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RayaSettingsTest {

    @Test
    fun `round trip mempertahankan pilihan yang masih ditawarkan`() {
        val original = RayaSettings(
            language = LanguageMode.Indonesia,
            albumColumns = 4,
            dateHeader = DateHeaderStyle.Ringkas,
            stackBursts = true,
            stackSimilarPhotos = true,
            gridLayout = GridLayoutMode.Mosaic,
            hideMomentScreenshots = true,
            hideMomentDownloads = true,
            fontScale = 1.2f,
            fontMode = FontMode.System,
            highContrast = true,
            largeTouchTargets = true,
            haptics = false,
            slideshowSeconds = 9,
            autoplayVideo = true,
            gifAutoplay = false,
            appLock = true,
            galleryLockMethod = GalleryLockMethod.RayaPin,
            autoLockMinutes = -1,
            autoCollectionsEnabled = false,
            motion = MotionMode.Ringan,
            doubleTapAction = DoubleTapAction.Favorit,
            showFilmstrip = false,
            gifGridAutoplay = true,
            blockScreenshotApp = true,
            showMemoryShortcut = false,
            saveSearchHistory = false,
            updateAutoCheck = false,
        )
        assertEquals(original, RayaSettings.deserialize(original.serialize()))
        assertEquals(original, RayaSettings.fromMap(original.toMap()))
    }

    @Test
    fun `nilai lama yang dipin dinormalisasi ke keputusan desain`() {
        val legacy = RayaSettings(
            thumbCornerDp = 18,
            thumbSpacingDp = 9,
            bottomBarOrder = moveTab(DEFAULT_TAB_ORDER, RayaTab.Tools, 0),
            badgeDuration = false,
            badgeVideoQuality = true,
            badgeAlbumApp = true,
            badgeAi = false,
            badgeFavorite = false,
            badgeFormat = true,
            bottomBarLabels = false,
            showMotif = false,
            fontMode = FontMode.DmSans,
            customAccentArgb = 0xFFB03A5B,
            motion = MotionMode.Mati,
            hapticIntensity = 3,
            swipeBetweenTabs = false,
            swipeDownSensitivity = 1.5f,
            doubleTapAction = DoubleTapAction.Favorit,
            slideshowStyle = SlideshowStyle.PhotoPrints,
            showFilmstrip = false,
            infoPanelDefault = true,
            maxZoom = 9f,
            resumeVideos = false,
            gifGridAutoplay = true,
            updateChannel = UpdateChannel.Nightly,
            updateAutoCheck = false,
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
            photoHdr = false,
            smartEditorSuggestions = false,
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
            galleryPerformance = GalleryPerformanceMode.HighQuality,
        )
        val s = RayaSettings.fromMap(legacy.toMap())
        val d = RayaSettings()
        assertEquals(2, s.thumbCornerDp)
        assertEquals(2, s.thumbSpacingDp)
        assertEquals(DEFAULT_TAB_ORDER, s.bottomBarOrder)
        assertTrue(s.badgeDuration)
        assertFalse(s.badgeVideoQuality)
        assertFalse(s.badgeAlbumApp)
        assertTrue(s.badgeAi)
        assertTrue(s.badgeFavorite)
        assertFalse(s.badgeFormat)
        assertTrue(s.bottomBarLabels)
        assertTrue(s.showMotif)
        assertEquals(FontMode.Limaraya, s.fontMode)
        assertEquals(d.customAccentArgb, s.customAccentArgb)
        assertEquals(MotionMode.Mati, s.motion)
        assertEquals(2, s.hapticIntensity)
        assertTrue(s.swipeBetweenTabs)
        assertEquals(1f, s.swipeDownSensitivity)
        assertEquals(DoubleTapAction.Favorit, s.doubleTapAction)
        assertEquals(SlideshowStyle.GentlePan, s.slideshowStyle)
        assertFalse(s.showFilmstrip)
        assertFalse(s.infoPanelDefault)
        assertEquals(6f, s.maxZoom)
        assertTrue(s.resumeVideos)
        assertTrue(s.gifGridAutoplay)
        assertEquals(d.updateChannel, s.updateChannel)
        assertFalse(s.updateAutoCheck)
        assertFalse(s.loopVideo)
        assertFalse(s.muteVideoStart)
        assertTrue(s.autoPip)
        assertEquals(10, s.seekStepSeconds)
        assertTrue(s.gestureVolume)
        assertTrue(s.gestureBrightness)
        assertTrue(s.keepScreenOnVideo)
        // Mode Aman satu paket: tidak bisa setengah.
        assertTrue(s.stripGps && s.stripDeviceExif && s.stripXmpIptc &&
            s.stripAiLabel && s.stripFileName)
        assertEquals(2048, s.amanPlusMaxSide)
        assertEquals(85, s.amanPlusQuality)
        assertEquals(ShareFormat.Jpeg, s.amanPlusFormat)
        assertTrue(s.warnShareOriginalGps)
        assertTrue(s.photoHdr)
        assertTrue(s.smartEditorSuggestions)
        assertTrue(s.blockScreenshotVault)
        assertTrue(s.blockScreenshotApp)
        assertTrue(s.hideHiddenFromSearch)
        assertTrue(s.showSmartAlbums)
        assertFalse(s.showMemoryShortcut)
        assertTrue(s.trashShowDaysLeft)
        assertTrue(s.confirmPermanentDelete)
        assertTrue(s.groupByMonthPinchOut)
        assertFalse(s.saveSearchHistory)
        assertTrue(s.fuzzySearch)
        assertEquals(256, s.thumbCacheLimitMb)
        assertEquals(GalleryPerformanceMode.Automatic, s.galleryPerformance)
    }

    @Test
    fun `satu toggle mirip menggabungkan burst dan foto mirip lama`() {
        val burstOnly = RayaSettings.fromMap(mapOf("stackBursts" to "true"))
        assertTrue(burstOnly.stackBursts && burstOnly.stackSimilarPhotos)
        val similarOnly = RayaSettings.fromMap(mapOf("stackSimilarPhotos" to "true"))
        assertTrue(similarOnly.stackBursts && similarOnly.stackSimilarPhotos)
        val off = RayaSettings.fromMap(emptyMap())
        assertFalse(off.stackBursts || off.stackSimilarPhotos)
    }

    @Test
    fun retiredChromePreferenceIsIgnoredWithoutChangingOtherPreferences() {
        for (legacy in listOf("Auto", "Liquid", "Solid", "unknown")) {
            val raw = mapOf("galleryGlassMode" to legacy, "albumColumns" to "4")
            val expected = RayaSettings(albumColumns = 4)
            assertEquals(expected, RayaSettings.fromMap(raw))
            assertEquals(expected, RayaSettings.deserialize(
                raw.entries.joinToString("\n") { "${it.key}=${it.value}" }))
            assertFalse(RayaSettings.fromMap(raw).toMap().containsKey("galleryGlassMode"))
        }
    }

    @Test
    fun autoplayRequiresAnExplicitNewOptIn() {
        assertFalse(RayaSettings.fromMap(mapOf("autoplayVideo" to "true")).autoplayVideo)
        assertFalse(RayaSettings.fromMap(mapOf("autoplayVideoEnabledV2" to "invalid")).autoplayVideo)
        val enabled = RayaSettings(autoplayVideo = true)
        assertTrue(RayaSettings.deserialize(enabled.serialize()).autoplayVideo)
        assertFalse(enabled.resetSection(SettingsSection.ViewerGerak).autoplayVideo)
    }

    @Test
    fun stackSettingsResetWithCollections() {
        val settings = RayaSettings(stackBursts = true, stackSimilarPhotos = true)
        assertTrue(settings.resetSection(SettingsSection.Tampilan).stackBursts)
        val reset = settings.resetSection(SettingsSection.Koleksi)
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
                "fontScale" to "NaN",
                "slideshowSeconds" to "99",
                "autoLockMinutes" to "999",
                "dateHeader" to "Ngawur",
                "badgeGps" to "iya",
            ),
        )
        assertEquals(5, s.albumColumns)
        assertEquals(1f, s.fontScale)
        assertEquals(15, s.slideshowSeconds)
        assertEquals(60, s.autoLockMinutes)
        assertEquals(DateHeaderStyle.Lengkap, s.dateHeader)
        assertFalse(s.toMap().containsKey("badgeGps"))
        // Kepala tanggal Sembunyi lama naik ke Lengkap; hanya dua pilihan kini.
        assertEquals(DateHeaderStyle.Lengkap,
            RayaSettings.fromMap(mapOf("dateHeader" to "Sembunyi")).dateHeader)
        assertEquals(DateHeaderStyle.Ringkas,
            RayaSettings.fromMap(mapOf("dateHeader" to "Ringkas")).dateHeader)
    }

    @Test
    fun `legacy GPS thumbnail preference is discarded without resetting other preferences`() {
        for (legacy in listOf("true", "false", "iya")) {
            val settings = RayaSettings.fromMap(mapOf("badgeGps" to legacy, "albumColumns" to "4"))
            assertEquals(4, settings.albumColumns)
            assertFalse(settings.toMap().containsKey("badgeGps"))
        }
    }

    @Test
    fun `reset privasi tidak menyentuh kunci app`() {
        val original = RayaSettings(
            appLock = true, galleryLockMethod = GalleryLockMethod.RayaPin, autoLockMinutes = -1,
        )
        val reset = original.resetSection(SettingsSection.Privasi)
        assertTrue(reset.appLock)
        assertEquals(GalleryLockMethod.RayaPin, reset.galleryLockMethod)
        assertEquals(-1, reset.autoLockMinutes)
    }

    @Test
    fun `reset per bagian hanya mengembalikan bagian itu`() {
        val changed = RayaSettings(
            language = LanguageMode.Indonesia,
            fontScale = 1.3f,
            highContrast = true,
            largeTouchTargets = true,
            haptics = false,
            slideshowSeconds = 12,
            autoplayVideo = true,
            stackBursts = true,
            stackSimilarPhotos = true,
        )
        val tampilan = changed.resetSection(SettingsSection.Tampilan)
        assertEquals(RayaSettings().language, tampilan.language)
        assertEquals(1f, tampilan.fontScale)
        assertFalse(tampilan.highContrast)
        assertFalse(tampilan.largeTouchTargets)
        assertEquals(12, tampilan.slideshowSeconds)
        assertTrue(tampilan.stackBursts)

        val viewer = changed.resetSection(SettingsSection.ViewerGerak)
        assertTrue(viewer.haptics)
        assertEquals(RayaSettings().slideshowSeconds, viewer.slideshowSeconds)
        assertFalse(viewer.autoplayVideo)
        assertEquals(1.3f, viewer.fontScale)

        val koleksi = changed.resetSection(SettingsSection.Koleksi)
        assertFalse(koleksi.stackBursts)
        assertEquals(12, koleksi.slideshowSeconds)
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
        val reset = updated.resetSection(SettingsSection.Koleksi)
        assertTrue(reset.confirmMoveToTrash)
        assertEquals(DeleteBehavior.AndroidTrash, reset.deleteBehavior)
    }

    @Test
    fun `kunci reset hanya field pilihan dan tepat satu bagian`() {
        val allKeys = RayaSettings().toMap().keys
        val sectionKeys = SettingsSection.entries.flatMap { it.keys }
        assertEquals(5, SettingsSection.entries.size)
        assertTrue(allKeys.containsAll(sectionKeys))
        assertEquals("Setiap kunci reset hanya di satu bagian",
            sectionKeys.size, sectionKeys.toSet().size)
        // Kunci app dan field yang dipin tidak pernah direset per bagian.
        for (protected in listOf(
            "appLock", "galleryLockMethod", "autoLockMinutes",
            "thumbCornerDp", "badgeAi", "stripGps", "updateChannel",
        )) {
            assertFalse(protected, protected in sectionKeys)
        }
    }

    @Test
    fun `enam warna tema dan migrasi aksen lama`() {
        assertTrue(isDarkTheme(ThemeMode.Sistem, systemDark = true))
        assertFalse(isDarkTheme(ThemeMode.Sistem, systemDark = false))
        assertFalse(isDarkTheme(ThemeMode.Terang, systemDark = true))
        assertTrue(isDarkTheme(ThemeMode.Gelap, systemDark = false))
        assertTrue(isDarkTheme(ThemeMode.Amoled, systemDark = false))

        assertEquals(
            listOf(
                AccentMode.Samudra, AccentMode.BenangMerah, AccentMode.Matahari,
                AccentMode.CahayaPersik, AccentMode.Glasier, AccentMode.RuangHijau,
            ),
            AccentMode.offered,
        )
        assertEquals(AccentMode.Samudra, RayaPrefs().accentMode)
        assertEquals(0xFF2948B8, accentSeedArgb(AccentMode.Samudra, 0L))
        assertEquals(0xFF8B263E, accentSeedArgb(AccentMode.BenangMerah, 0L))
        assertEquals(0xFFE9BD42, accentSeedArgb(AccentMode.Matahari, 0L))
        assertEquals(0xFF914F69, accentSeedArgb(AccentMode.CahayaPersik, 0L))
        assertEquals(0xFF397579, accentSeedArgb(AccentMode.Glasier, 0L))
        assertEquals(0xFF536B56, accentSeedArgb(AccentMode.RuangHijau, 0L))
        // Aksen lama ke warna member terdekat; Material You/kustom ke Bobby.
        assertEquals(AccentMode.Samudra, AccentMode.fromStored("MaterialYou"))
        assertEquals(AccentMode.Samudra, AccentMode.fromStored("Kustom"))
        assertEquals(AccentMode.Samudra, AccentMode.fromStored("Limaraya"))
        assertEquals(AccentMode.Samudra, AccentMode.fromStored("Langit"))
        assertEquals(AccentMode.BenangMerah, AccentMode.fromStored("Burgundy"))
        assertEquals(AccentMode.BenangMerah, AccentMode.fromStored("Delima"))
        assertEquals(AccentMode.Matahari, AccentMode.fromStored("Oranye"))
        assertEquals(AccentMode.Matahari, AccentMode.fromStored("Kunyit"))
        assertEquals(AccentMode.CahayaPersik, AccentMode.fromStored("MerahMuda"))
        assertEquals(AccentMode.CahayaPersik, AccentMode.fromStored("Anggrek"))
        assertEquals(AccentMode.Glasier, AccentMode.fromStored("Toska"))
        assertEquals(AccentMode.RuangHijau, AccentMode.fromStored("Olive"))
        assertEquals(AccentMode.RuangHijau, AccentMode.fromStored("Rimba"))
        assertNull(AccentMode.fromStored("Ngawur"))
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

    @Test
    fun `gerbang pengelompokan otomatis menghormati saklar dan jeda`() {
        assertTrue(autoCollectionsShouldRun(enabled = true, paused = false))
        assertFalse(autoCollectionsShouldRun(enabled = true, paused = true))
        assertFalse(autoCollectionsShouldRun(enabled = false, paused = false))
        assertFalse(autoCollectionsShouldRun(enabled = false, paused = true))
        // Cadangan lama tanpa kunci saklar: bawaan hidup.
        assertTrue(RayaSettings.fromMap(emptyMap()).autoCollectionsEnabled)
    }
}
