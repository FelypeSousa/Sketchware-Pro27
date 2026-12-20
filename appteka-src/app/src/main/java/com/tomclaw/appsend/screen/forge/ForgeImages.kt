package com.tomclaw.appsend.screen.forge

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.ImageView

/**
 * Real Sketchware Forge icon and screenshots for the Forge tab.
 *
 * The images ship as Base64 text assets (the .b64 files under
 * assets/forge) instead of binary files: the GitHub snapshot push
 * only carries UTF-8 text,
 * so a .jpg in the tree would never reach the repository. Each asset
 * is a JPEG (icon 192x192, screenshots 480px wide, quality 72)
 * encoded as wrapped Base64 lines.
 */
object ForgeImages {

    const val ICON = "forge/icon.b64"

    val SCREENSHOTS = listOf(
        "forge/screenshot_1.b64",
        "forge/screenshot_2.b64",
        "forge/screenshot_3.b64",
        "forge/screenshot_4.b64"
    )

    private val cache = mutableMapOf<String, Bitmap>()

    /** Sets the decoded bitmap, keeping the placeholder on failure. */
    fun into(imageView: ImageView, assetPath: String) {
        load(imageView.context, assetPath)?.let(imageView::setImageBitmap)
    }

    @Synchronized
    fun load(context: Context, assetPath: String): Bitmap? {
        cache[assetPath]?.let { return it }
        val bitmap = runCatching {
            val encoded = context.assets.open(assetPath).bufferedReader().use { it.readText() }
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
        if (bitmap != null) {
            cache[assetPath] = bitmap
        }
        return bitmap
    }

}
