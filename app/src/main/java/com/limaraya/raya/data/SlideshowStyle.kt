package com.limaraya.raya.data

/** Presentation-only styles. Gallery thumbnails and video playback never use them. */
enum class SlideshowStyle {
    GentlePan, Dissolve, PhotoPrints, Slide;

    val label: String get() = when (this) {
        GentlePan -> t("Gentle pan", "Gerak lembut")
        Dissolve -> t("Film dissolve", "Dissolve film")
        PhotoPrints -> t("Photo prints", "Cetakan foto")
        Slide -> t("Simple slide", "Geser sederhana")
    }

    val description: String get() = when (this) {
        GentlePan -> t("A slow, restrained zoom.", "Zoom perlahan dan lembut.")
        Dissolve -> t("Still photos blend; swipes stay direct.", "Foto diam berbaur; geseran tetap langsung.")
        PhotoPrints -> t("Matte prints glide and tilt lightly.", "Cetakan matte meluncur dengan sedikit kemiringan.")
        Slide -> t("Clean page movement, no photo effects.", "Perpindahan sederhana tanpa efek foto.")
    }
}
