package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumCoverTest {
    private val camera = CollectionFolderKey("external_primary", "DCIM/Camera")
    private val downloads = CollectionFolderKey("external_primary", "Download")

    private fun identity(
        id: Long,
        folder: CollectionFolderKey? = camera,
        added: Long = 100L,
        trashed: Boolean = false,
        archived: Boolean = false,
    ) = CoverIdentity(
        mediaId = id,
        uri = "content://media/external/images/media/$id",
        dateAddedSec = added,
        refKey = "16:external_primarycontent://media/external/images/media/$id",
        folder = folder,
        trashed = trashed,
        archived = archived,
    )

    private fun choice(id: Long, folder: CollectionFolderKey? = camera, added: Long = 100L) =
        CoverChoice(
            mediaId = id,
            uri = "content://media/external/images/media/$id",
            revision = "a=$added;g=7;m=900",
            refKey = "16:external_primarycontent://media/external/images/media/$id",
            folder = folder,
        )

    @Test fun chosenCoverRendersOnlyWhileStillMemberVisibleAndSameIdentity() {
        val members = listOf(identity(1), identity(2), identity(3))
        assertEquals(2L, resolveCover(choice(2), members) { it }?.mediaId)
        // Pindah keluar folder: bukan anggota lagi, sampul bawaan.
        assertEquals(1L, resolveCover(choice(2), listOf(identity(1), identity(3))) { it }?.mediaId)
        // Diarsipkan: tidak dirender, jatuh ke anggota tampil pertama.
        assertEquals(
            1L,
            resolveCover(choice(2), listOf(identity(1), identity(2, archived = true))) { it }?.mediaId,
        )
        // Di sampah: sama.
        assertEquals(
            1L,
            resolveCover(choice(2), listOf(identity(1), identity(2, trashed = true))) { it }?.mediaId,
        )
        // Id dipakai ulang foto lain (dateAdded beda): bukan sampul.
        assertEquals(
            1L,
            resolveCover(choice(2), listOf(identity(1), identity(2, added = 555L))) { it }?.mediaId,
        )
        // Tanpa pilihan: otomatis anggota tampil pertama, arsip dilewati.
        assertEquals(
            3L,
            resolveCover(null, listOf(identity(1, archived = true), identity(3))) { it }?.mediaId,
        )
        // Semua arsip: tetap sampul pertama seperti perilaku lama.
        assertEquals(
            1L,
            resolveCover(null, listOf(identity(1, archived = true))) { it }?.mediaId,
        )
        assertNull(resolveCover(choice(2), emptyList<CoverIdentity>()) { it })
    }

    @Test fun editedPhotoKeepsCoverBecauseRevisionAnchorsDateAdded() {
        // generationModified/dateModified berubah sesudah edit; identitas
        // sampul bertumpu dateAdded, jadi edit tidak mereset.
        val edited = identity(2)
        assertTrue(choice(2).matches(edited))
        assertFalse(
            coverShouldReset(choice(2), edited, memberNow = true, archivedKeys = emptySet()),
        )
    }

    @Test fun resetOnlyOnDefinitiveEvidenceNotOnAbsence() {
        val chosen = choice(2)
        // Absen: terhapus permanen/brankas/SD lepas/izin terbatas tak
        // terbedakan, tersimpan tidak dihapus, render sudah fallback.
        assertFalse(coverShouldReset(chosen, null, null, emptySet()))
        // Arsip definitif walau fotonya tidak tampil.
        assertTrue(coverShouldReset(chosen, null, null, setOf(chosen.uri)))
        // Sampah definitif.
        assertTrue(coverShouldReset(chosen, null, null, emptySet(), inTrash = true))
        // Masih ada tetapi pindah keluar: definitif.
        assertTrue(
            coverShouldReset(chosen, identity(2, folder = downloads), false, emptySet()),
        )
        // Id dipakai ulang: definitif.
        assertTrue(
            coverShouldReset(chosen, identity(2, added = 555L), true, emptySet()),
        )
        // Masih anggota tampil: tidak reset.
        assertFalse(coverShouldReset(chosen, identity(2), true, emptySet()))
    }

    @Test fun folderCoverSetRejectsNonMemberArchivedAndTrashed() {
        val owner = folderCoverOwner(camera)
        val members = listOf(identity(1), identity(2))
        val set = setFolderCover(emptyMap(), owner, choice(2), members)
        assertEquals(choice(2), set[owner])
        // Bukan anggota folder pemilik.
        assertEquals(
            set,
            setFolderCover(set, owner, choice(9), members),
        )
        // Pemilik folder lain dari folder foto: ditolak.
        assertEquals(
            set,
            setFolderCover(set, owner, choice(2, downloads), listOf(identity(2, downloads))),
        )
        // Arsip/sampah saat dipilih ditolak.
        assertTrue(
            setFolderCover(emptyMap(), owner, choice(2), listOf(identity(2, archived = true)))
                .isEmpty(),
        )
        assertTrue(
            setFolderCover(emptyMap(), owner, choice(2), listOf(identity(2, trashed = true)))
                .isEmpty(),
        )
        // Hapus pilihan kembali bawaan.
        assertTrue(setFolderCover(set, owner, null, members).isEmpty())
    }

    @Test fun folderCoverResetsFollowDefinitiveEvidence() {
        val owner = folderCoverOwner(camera)
        val covers = mapOf(owner to choice(2))
        // Masih anggota: tidak reset.
        assertTrue(
            folderCoverResets(covers, listOf(identity(1), identity(2)), emptyList(), emptySet())
                .isEmpty(),
        )
        // Absen saja: tidak reset tersimpan.
        assertTrue(
            folderCoverResets(covers, listOf(identity(1)), emptyList(), emptySet()).isEmpty(),
        )
        // Pindah folder: reset.
        assertEquals(
            setOf(owner),
            folderCoverResets(
                covers, listOf(identity(2, folder = downloads)), emptyList(), emptySet(),
            ),
        )
        // Masuk Sampah: reset.
        assertEquals(
            setOf(owner),
            folderCoverResets(covers, emptyList(), listOf(identity(2, trashed = true)), emptySet()),
        )
        // Diarsipkan: reset walau tidak ada di daftar tampil.
        assertEquals(
            setOf(owner),
            folderCoverResets(covers, emptyList(), emptyList(), setOf(choice(2).uri)),
        )
        // Id dipakai ulang: reset.
        assertEquals(
            setOf(owner),
            folderCoverResets(covers, listOf(identity(2, added = 555L)), emptyList(), emptySet()),
        )
    }

    @Test fun manualCollectionCoverResetsOnExcludeUnlinkArchiveAndMoveOut() {
        val linked = RayaCollection(
            "c1", "Trip", folderKeys = setOf(camera), coverChoice = choice(2),
        )
        val visible = listOf(identity(1), identity(2))
        assertTrue(collectionCoverResets(listOf(linked), visible, emptyList(), emptySet()).isEmpty())
        // Dikeluarkan dari koleksi: transform langsung membersihkan.
        val excluded = excludeCollectionItems(
            linked, listOf(CollectionMediaRef(choice(2).refKey, camera)),
        )
        assertNull(excluded.coverChoice)
        // Tautan folder dilepas: sampul dari folder itu reset.
        assertNull(removeCollectionFolders(linked, setOf(camera)).coverChoice)
        // Pilihan langsung tetap hidup walau tautan dilepas.
        val direct = linked.copy(mediaKeys = setOf(choice(2).refKey))
        assertEquals(choice(2), removeCollectionFolders(direct, setOf(camera)).coverChoice)
        // Arsip: reset tersimpan.
        assertEquals(
            setOf("c1"),
            collectionCoverResets(listOf(linked), listOf(identity(1)), emptyList(), setOf(choice(2).uri)),
        )
        // Foto masih tampil tetapi sudah pindah keluar folder tertaut.
        assertEquals(
            setOf("c1"),
            collectionCoverResets(
                listOf(linked), listOf(identity(2, folder = downloads)), emptyList(), emptySet(),
            ),
        )
        // Absen saja (SD/izin/brankas): tidak reset tersimpan.
        assertTrue(
            collectionCoverResets(listOf(linked), listOf(identity(1)), emptyList(), emptySet())
                .isEmpty(),
        )
        // Sampah: reset.
        assertEquals(
            setOf("c1"),
            collectionCoverResets(
                listOf(linked), emptyList(), listOf(identity(2, trashed = true)), emptySet(),
            ),
        )
    }

    @Test fun manualCoverMustBelongAtSelectionTime() {
        val collection = RayaCollection("c1", "Trip", folderKeys = setOf(camera))
        assertEquals(choice(2), setCollectionCoverChoice(collection, choice(2)).coverChoice)
        // Folder lain yang tidak tertaut dan bukan pilihan langsung.
        assertNull(setCollectionCoverChoice(collection, choice(2, downloads)).coverChoice)
        // Dikeluarkan (excluded) tidak bisa jadi sampul.
        val excluded = collection.copy(excludedKeys = setOf(choice(2).refKey))
        assertNull(setCollectionCoverChoice(excluded, choice(2)).coverChoice)
        // Hapus pilihan kembali bawaan.
        assertNull(setCollectionCoverChoice(collection.copy(coverChoice = choice(2)), null).coverChoice)
    }

    @Test fun codecRoundTripsAndRejectsCorruptOrOversized() {
        val covers = mapOf(
            folderCoverOwner(camera) to choice(2),
            bucketCoverOwner(42L) to CoverChoice.legacy(choice(3).refKey, camera),
        )
        assertEquals(covers, decodeAlbumCovers(encodeAlbumCovers(covers)))
        assertEquals(emptyMap<String, CoverChoice>(), decodeAlbumCovers(null))
        assertNull(decodeAlbumCovers("bukan json"))
        assertNull(decodeAlbumCovers("""{"version":2,"covers":{}}"""))
        assertNull(
            decodeAlbumCovers(
                """{"version":1,"covers":{"x:jahat":{"id":1,"uri":"content://media/a","revision":"a=1","ref":"r"}}}""",
            ),
        )
    }

    @Test fun restoredFolderCoversRevalidatedAgainstCurrentLibrary() {
        val owner = folderCoverOwner(camera)
        val incoming = mapOf(
            owner to choice(2),
            folderCoverOwner(downloads) to choice(3, downloads),
        )
        // Hanya yang ada, identitas persis, masih di folder pemiliknya.
        assertEquals(
            mapOf(owner to choice(2)),
            validatedRestoredFolderCovers(incoming, listOf(identity(1), identity(2))),
        )
        // Sudah pindah folder di perangkat tujuan: tidak dibawa.
        assertTrue(
            validatedRestoredFolderCovers(incoming, listOf(identity(2, folder = downloads)))
                .isEmpty(),
        )
        // Diarsipkan di perangkat tujuan: tidak dibawa.
        assertTrue(
            validatedRestoredFolderCovers(incoming, listOf(identity(2, archived = true)))
                .isEmpty(),
        )
        // Id dipakai ulang: tidak dibawa.
        assertTrue(
            validatedRestoredFolderCovers(incoming, listOf(identity(2, added = 555L))).isEmpty(),
        )
    }

    @Test fun legacyChoiceValidatesByReferenceAndEffectiveUri() {
        val legacy = CoverChoice.legacy(choice(2).refKey)
        assertTrue(legacy.valid())
        assertEquals(choice(2).uri, legacy.effectiveUri())
        assertTrue(legacy.matches(identity(2)))
        assertFalse(legacy.matches(identity(3)))
        assertEquals(
            2L,
            resolveCover(legacy, listOf(identity(1), identity(2))) { it }?.mediaId,
        )
    }

    @Test fun corruptLegacyLengthPrefixNeverCrashes() {
        // Regression: "-5:x" once passed valid() and crashed
        // effectiveUri() with a negative substring index on every
        // surface that opened the album.
        val negative = CoverChoice.legacy("-5:x")
        assertFalse(negative.valid())
        assertEquals("", negative.effectiveUri())
        assertEquals("", CoverChoice.legacy("-1:content://media/1").effectiveUri())
        assertEquals("", CoverChoice.legacy("999:x").effectiveUri())
        assertEquals("", CoverChoice.legacy("2147483647:x").effectiveUri())
        assertNull(decodeAlbumCovers(encodeAlbumCovers(mapOf("f:2147483647:x" to choice(2)))))
        assertEquals("", CoverChoice.legacy("tanpa-separator").effectiveUri())
        assertEquals("", CoverChoice.legacy(":x").effectiveUri())
        // Opaque pre-length-prefix keys stay valid (old backups).
        assertTrue(CoverChoice.legacy("old-1").valid())
        // Blank volume is a real shape: "0:" + uri.
        assertEquals(
            "content://media/7",
            CoverChoice.legacy("0:content://media/7").effectiveUri(),
        )
        // Corrupt rows are dropped at decode, not at render.
        assertNull(
            decodeAlbumCovers(
                """{"version":1,"covers":{"b:42":{"id":-1,"uri":"","revision":"","ref":"-5:x"}}}""",
            ),
        )
    }
}
