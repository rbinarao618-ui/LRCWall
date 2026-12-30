package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.BratTheme
import java.io.OutputStream

/**
 * Exports a 1080x1080 PNG lyric card styled after https://github.com/Jalpan04/brat-text-generator
 * directly into the device gallery via MediaStore (zero broad storage permissions needed on Android 10+).
 */
object BratCardExporter {

    fun saveBratCard(
        context: Context,
        text: String,
        theme: BratTheme,
        blurAmount: Float
    ): Result<String> {
        val cleanText = text.trim().lowercase().ifEmpty { "lyricwall" }
        val size = 1080
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Authentic solid Brat background (#8ACE00 green, #FFFFFF white, or #000000 black)
        canvas.drawColor(theme.bgHex.toInt())

        val typeface = runCatching {
            ResourcesCompat.getFont(context, R.font.archivo_narrow)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD

        val wordCount = cleanText.split(Regex("\\s+")).size
        val fontSize = when {
            wordCount <= 2 -> 185f
            wordCount <= 5 -> 132f
            wordCount <= 10 -> 96f
            else -> 76f
        }

        val pad = 92f
        val maxW = (size - pad * 2).toInt()

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = theme.textHex.toInt()
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            textSize = fontSize
            textScaleX = 0.86f
            letterSpacing = -0.025f
        }

        val blurPx = (blurAmount.coerceIn(0f, 1f) * 7.5f)
        if (blurPx > 0.3f) {
            paint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
        }

        val layout = StaticLayout.Builder.obtain(cleanText, 0, cleanText.length, paint, maxW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 0.98f)
            .setIncludePad(false)
            .build()

        canvas.save()
        canvas.translate(pad, (size - layout.height) / 2f)
        layout.draw(canvas)
        canvas.restore()

        val filename = "brat_lyric_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LyricWall")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        return runCatching {
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create MediaStore entry")
            val stream: OutputStream = resolver.openOutputStream(uri)
                ?: error("Could not open output stream")
            stream.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            bitmap.recycle()
            filename
        }.onFailure {
            bitmap.recycle()
        }
    }
}
