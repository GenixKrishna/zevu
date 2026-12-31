package com.krishna.zevu.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache

/**
 * Extracts and LRU-caches real installed application icons from Android PackageManager.
 * Kept small (96px max) for minimal memory footprint on 6GB RAM devices.
 */
object AppIconCache {

    private val cache = LruCache<String, Bitmap>(48)

    fun getAppIcon(context: Context, packageName: String, sizePx: Int = 96): Bitmap? {
        if (packageName.isBlank()) return null
        cache.get(packageName)?.let { return it }
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bmp = if (drawable is BitmapDrawable && drawable.bitmap != null &&
                drawable.bitmap.width <= sizePx * 2 && drawable.bitmap.height <= sizePx * 2
            ) {
                Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
            } else {
                Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).also { target ->
                    val canvas = Canvas(target)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                }
            }
            cache.put(packageName, bmp)
            bmp
        }.getOrNull()
    }

    fun clear() {
        cache.evictAll()
    }
}
