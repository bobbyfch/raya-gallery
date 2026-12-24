package com.limaraya.raya.data

/**
 * Sisa jeda PIN yang tidak bisa dipotong dengan mengubah jam dinding.
 *
 * Selama boot yang sama, jam monotonik (elapsedRealtime) yang menentukan:
 * memajukan jam perangkat tidak mengubah sisa. Sesudah reboot jam
 * monotonik mulai lagi dari nol, jadi dipakai jam dinding yang dicap
 * durasi jeda awal — memundurkan jam tidak bisa memperpanjang jeda
 * melebihi durasinya, dan pengguna sah tidak terkunci lebih lama dari
 * yang dijanjikan. Reboot + memajukan jam sekaligus tetap bisa memotong
 * sisa; tanpa sumber waktu tepercaya itu tidak bisa dicegah di aplikasi
 * offline, dan PIN di sini gerbang aplikasi, bukan kunci enkripsi.
 */
internal fun pinLockoutRemainingMs(
    durationMs: Long,
    startedElapsedMs: Long,
    storedBootCount: Int,
    lockedUntilWallMs: Long,
    nowElapsedMs: Long,
    nowBootCount: Int,
    nowWallMs: Long,
): Long {
    if (durationMs <= 0L) {
        // State lama sebelum durasi dicatat: jam dinding, dicap 5 menit.
        return (lockedUntilWallMs - nowWallMs).coerceIn(0L, 300_000L)
    }
    val sameBoot = storedBootCount >= 0 && nowBootCount == storedBootCount &&
        nowElapsedMs >= startedElapsedMs
    return if (sameBoot) {
        (durationMs - (nowElapsedMs - startedElapsedMs)).coerceAtLeast(0L)
    } else {
        (lockedUntilWallMs - nowWallMs).coerceIn(0L, durationMs)
    }
}

/** Jeda sesudah kegagalan ke-[fails]: 0 di bawah 5, lalu 30 dtk berlipat, maks 5 menit. */
internal fun pinLockoutDelayMs(fails: Int): Long {
    if (fails < 5) return 0L
    val over = (fails - 5).coerceAtMost(4)
    return (30_000L shl over).coerceAtMost(300_000L)
}
