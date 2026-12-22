package com.limaraya.raya.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/** The limited-library provider is refreshing its authoritative allowed URIs. */
internal val LocalMediaScopeReview = staticCompositionLocalOf { false }
