package com.example.focus

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

fun drawableToBitmap(drawable: Drawable): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap
    }
    val bitmap = if (drawable.intrinsicWidth <= 0 || drawable.intrinsicHeight <= 0) {
        Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    } else {
        Bitmap.createBitmap(drawable.intrinsicWidth, drawable.intrinsicHeight, Bitmap.Config.ARGB_8888)
    }
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

object AppIconCache {
    private val cache = ConcurrentHashMap<String, Bitmap>()

    fun getCached(packageName: String): Bitmap? = cache[packageName]

    fun get(context: Context, packageName: String): Bitmap? {
        val cached = cache[packageName]
        if (cached != null) return cached
        return try {
            val pm = context.packageManager
            val drawable = pm.getApplicationIcon(packageName)
            val bmp = drawableToBitmap(drawable)
            cache[packageName] = bmp
            bmp
        } catch (e: Exception) {
            null
        }
    }
}

@Composable
fun getAppIconBitmap(context: Context, packageName: String): Bitmap? {
    var bitmap by remember(packageName) { mutableStateOf<Bitmap?>(AppIconCache.getCached(packageName)) }
    if (bitmap == null) {
        LaunchedEffect(packageName) {
            val bmp = withContext(Dispatchers.IO) {
                AppIconCache.get(context, packageName)
            }
            bitmap = bmp
        }
    }
    return bitmap
}
