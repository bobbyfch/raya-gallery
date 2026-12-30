package com.limaraya.raya.feature.viewer

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.util.Rational
import androidx.compose.runtime.compositionLocalOf
import kotlin.math.roundToInt

/** The system PiP window is video-only; entering/exiting does not mutate the viewer's chrome preference. */
internal val LocalRayaPictureInPicture = compositionLocalOf { false }

/** A bounded aspect ratio accepted by Android, including unknown/invalid metadata. */
internal fun pictureInPictureAspectUnits(width: Int, height: Int): Int =
    if (width <= 0 || height <= 0) 1778
    else (width.toDouble() / height).coerceIn(0.42, 2.38).times(1000).roundToInt()

/** Auto-PiP is for the active, intentionally playing video, never another route or a dialog. */
internal fun videoAutoPictureInPictureAllowed(
    isCurrent: Boolean,
    playing: Boolean,
    obstructed: Boolean,
    privacyProtected: Boolean,
    supported: Boolean,
): Boolean = isCurrent && playing && !obstructed && !privacyProtected && supported

internal fun supportsVideoPictureInPicture(activity: Activity?): Boolean =
    activity?.packageManager?.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) == true

/** A device can support PiP while the user or policy denies it. Treat rejection as a normal fallback. */
internal fun enterVideoPictureInPicture(activity: Activity, width: Int, height: Int): Boolean {
    if (!supportsVideoPictureInPicture(activity) || activity.isFinishing || activity.isDestroyed ||
        activity.isInPictureInPictureMode
    ) return false
    return runCatching {
        activity.enterPictureInPictureMode(
            PictureInPictureParams.Builder()
                .setAspectRatio(Rational(pictureInPictureAspectUnits(width, height), 1000))
                .build(),
        )
    }.getOrDefault(false)
}
