package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Decodes static brand PNG logos once off the main thread and keeps them in memory
 * so switching tabs to ApkSplit or Profile never stalls the UI thread decoding images.
 */
object BrandAssetCache {
    private val bitmaps = ConcurrentHashMap<Int, ImageBitmap>()

    fun getCached(resId: Int): ImageBitmap? = bitmaps[resId]

    fun preloadDefaults(context: Context) {
        val appCtx = context.applicationContext
        decodeIfMissing(appCtx, R.drawable.apksplit_app_logo, 256)
        decodeIfMissing(appCtx, R.drawable.tk_official_logo, 256)
    }

    fun getOrDecode(context: Context, resId: Int, targetPx: Int = 256): ImageBitmap? {
        bitmaps[resId]?.let { return it }
        return decodeIfMissing(context.applicationContext, resId, targetPx)
    }

    private fun decodeIfMissing(context: Context, resId: Int, targetPx: Int): ImageBitmap? {
        bitmaps[resId]?.let { return it }
        val bmp = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            var sample = 1
            while (bounds.outWidth / sample > targetPx * 2 || bounds.outHeight / sample > targetPx * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeResource(context.resources, resId, opts)?.asImageBitmap()
        }.getOrNull()
        if (bmp != null) {
            bitmaps.putIfAbsent(resId, bmp)
        }
        return bitmaps[resId] ?: bmp
    }
}

@Composable
fun rememberCachedLogo(resId: Int, targetPx: Int = 256): ImageBitmap? {
    val context = androidx.compose.ui.platform.LocalContext.current
    val state by produceState<ImageBitmap?>(
        initialValue = BrandAssetCache.getCached(resId),
        key1 = resId
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            BrandAssetCache.getOrDecode(context, resId, targetPx)
        }
    }
    return state
}
