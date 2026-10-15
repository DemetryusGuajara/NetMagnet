package com.example.ui.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat

/**
 * Rasterises the bundled VectorDrawable icons into Android Bitmaps.
 *
 * The generator UI and the generated APK launcher icon must show the exact
 * same glyph, so both use these bundled vectors instead of two unrelated
 * icon sets. [IconCatalog] keeps the Compose vectors for the picker preview.
 */
object VectorIcons {

    /** Draws a bundled vector at [size] px, tinted with [tint]. */
    fun draw(context: Context, resId: Int, tint: Int, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val drawable = ContextCompat.getDrawable(context, resId)
        if (drawable != null) {
            drawable.setBounds(0, 0, size, size)
            DrawableCompat.setTint(drawable, tint)
            drawable.draw(canvas)
        }
        return bmp
    }

    fun drawWhite(context: Context, resId: Int, size: Int): Bitmap {
        return draw(context, resId, 0xFFFFFFFF.toInt(), size)
    }
}