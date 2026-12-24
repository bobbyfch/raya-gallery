package com.limaraya.raya

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Parcel
import android.widget.RemoteViews
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.limaraya.raya.feature.shortcuts.PHOTO_WIDGET_MAX_EDGE
import com.limaraya.raya.feature.shortcuts.WidgetPhotoSpec
import com.limaraya.raya.feature.shortcuts.PhotoWidgetStyle
import com.limaraya.raya.feature.shortcuts.WidgetPhotoMode
import com.limaraya.raya.feature.shortcuts.renderStudioPhoto
import com.limaraya.raya.feature.shortcuts.renderWidgetPhoto
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Android 17 caps RemoteViews bitmap memory. Every widget style must keep
 * rendering a single bitmap inside the 384px edge budget, whatever size the
 * launcher reports. Synthetic bitmaps only; no user photos.
 */
@RunWith(AndroidJUnit4::class)
class WidgetBitmapBudgetTest {

    private fun synthetic(width: Int, height: Int): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }

    private fun assertWithinBudget(bitmap: Bitmap) {
        assertTrue("width ${bitmap.width}", bitmap.width in 1..PHOTO_WIDGET_MAX_EDGE)
        assertTrue("height ${bitmap.height}", bitmap.height in 1..PHOTO_WIDGET_MAX_EDGE)
        assertTrue(
            "byteCount ${bitmap.byteCount}",
            bitmap.byteCount <= PHOTO_WIDGET_MAX_EDGE * PHOTO_WIDGET_MAX_EDGE * 4,
        )
    }

    @Test
    fun everyStyleRendersWithinBudget() {
        val source = synthetic(1600, 1200)
        try {
            for (style in PhotoWidgetStyle.entries) {
                val rendered = renderWidgetPhoto(source, style, 1200, 800)
                try {
                    assertWithinBudget(rendered)
                } finally {
                    rendered.recycle()
                }
            }
        } finally {
            source.recycle()
        }
    }

    @Test
    fun collageComposesToOneBoundedBitmap() {
        val photos = List(4) { synthetic(900, 900) }
        try {
            val spec = WidgetPhotoSpec(mode = WidgetPhotoMode.Collage)
            val rendered = renderStudioPhoto(photos, spec, 0, 1200, 1200)
            try {
                assertWithinBudget(rendered)
            } finally {
                rendered.recycle()
            }
        } finally {
            photos.forEach(Bitmap::recycle)
        }
    }

    @Test
    fun remoteViewsPayloadStaysSmall() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = synthetic(1600, 1200)
        try {
            val rendered = renderWidgetPhoto(source, PhotoWidgetStyle.Rounded, 1200, 800)
            try {
                val views = RemoteViews(context.packageName, R.layout.raya_photo_widget)
                views.setImageViewBitmap(R.id.raya_photo_widget_image, rendered)
                val parcel = Parcel.obtain()
                try {
                    views.writeToParcel(parcel, 0)
                    // Well under the ~1 MB Binder transaction ceiling.
                    assertTrue("parcel ${parcel.dataSize()}", parcel.dataSize() < 900_000)
                } finally {
                    parcel.recycle()
                }
            } finally {
                rendered.recycle()
            }
        } finally {
            source.recycle()
        }
    }
}
