package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ImageCompressionHelper {
    private const val MAX_DIMENSION_PX = 720
    private const val WEBP_QUALITY = 80
    private const val WIDGET_BG_DIR = "widget_backgrounds"

    /**
     * Loads a user-picked image URI, scales/crops it to max 720px on the longest side,
     * and saves it as WebP quality 80 inside app-private storage for RemoteViews memory safety.
     */
    suspend fun compressAndSaveWidgetBackground(
        context: Context,
        appWidgetId: Int,
        sourceUri: Uri,
        aspectRatio: Float? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bgDir = File(context.filesDir, WIDGET_BG_DIR).apply { mkdirs() }
            // Delete previous background files for this widgetId
            bgDir.listFiles { file -> file.name.startsWith("widget_bg_${appWidgetId}_") }
                ?.forEach { it.delete() }

            val decoded = decodeScaledBitmap(context, sourceUri, MAX_DIMENSION_PX)
                ?: error("Не удалось декодировать выбранное изображение")

            val cropped = if (aspectRatio != null && aspectRatio > 0f) {
                centerCropToAspect(decoded, aspectRatio).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val finalBitmap = ensureMaxDimension(cropped, MAX_DIMENSION_PX).also {
                if (it !== cropped) cropped.recycle()
            }

            val outFile = File(bgDir, "widget_bg_${appWidgetId}_${System.currentTimeMillis()}.webp")
            FileOutputStream(outFile).use { out ->
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                finalBitmap.compress(format, WEBP_QUALITY, out)
            }
            finalBitmap.recycle()
            outFile.absolutePath
        }
    }

    suspend fun compressAndSaveAppBackground(
        context: Context,
        sourceUri: Uri,
    ): Result<String> = compressAndSaveWidgetBackground(
        context = context,
        appWidgetId = 0,
        sourceUri = sourceUri,
        aspectRatio = null,
    )

    fun deleteWidgetBackground(context: Context, appWidgetId: Int) {
        val bgDir = File(context.filesDir, WIDGET_BG_DIR)
        if (!bgDir.exists()) return
        bgDir.listFiles { file -> file.name.startsWith("widget_bg_${appWidgetId}_") }
            ?.forEach { it.delete() }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val longest = max(w, h)
                if (longest > maxDim && longest > 0) {
                    val scale = maxDim.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        max(1, (w * scale).roundToInt()),
                        max(1, (h * scale).roundToInt()),
                    )
                }
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        var sampleSize = 1
        while (max(bounds.outWidth / (sampleSize * 2), bounds.outHeight / (sampleSize * 2)) >= maxDim) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    }

    private fun centerCropToAspect(source: Bitmap, targetAspect: Float): Bitmap {
        val srcW = source.width
        val srcH = source.height
        if (srcW <= 0 || srcH <= 0) return source
        val srcAspect = srcW.toFloat() / srcH.toFloat()
        if (kotlin.math.abs(srcAspect - targetAspect) < 0.03f) return source

        val cropW: Int
        val cropH: Int
        if (srcAspect > targetAspect) {
            cropH = srcH
            cropW = min(srcW, max(1, (srcH * targetAspect).roundToInt()))
        } else {
            cropW = srcW
            cropH = min(srcH, max(1, (srcW / targetAspect).roundToInt()))
        }
        val x = max(0, (srcW - cropW) / 2)
        val y = max(0, (srcH - cropH) / 2)
        return Bitmap.createBitmap(source, x, y, cropW, cropH)
    }

    private fun ensureMaxDimension(source: Bitmap, maxDim: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxDim) return source
        val scale = maxDim.toFloat() / longest.toFloat()
        val newW = max(1, (source.width * scale).roundToInt())
        val newH = max(1, (source.height * scale).roundToInt())
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}
