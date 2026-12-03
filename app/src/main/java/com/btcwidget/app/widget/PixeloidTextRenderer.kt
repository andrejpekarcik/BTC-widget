package com.btcwidget.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.util.TypedValue
import androidx.annotation.ColorInt
import androidx.annotation.FontRes
import androidx.core.content.res.ResourcesCompat
import com.btcwidget.app.R
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

enum class PixeloidFont(@FontRes val resId: Int) {
    SANS_REGULAR(R.font.pixeloid_sans),
    SANS_BOLD(R.font.pixeloid_sans_bold),
    MONO(R.font.pixeloid_mono),
}

data class RenderedTextBitmap(
    val bitmap: Bitmap,
    val glyphTopPx: Float,
    val glyphBottomPx: Float,
)

/**
 * Renders text with bundled Pixeloid TrueType fonts into tight ARGB_8888 bitmaps for RemoteViews.
 * Android AppWidgets (RemoteViews) are inflated in the launcher process and ignore custom @font
 * resources on TextViews, so bitmap rendering guarantees Pixeloid renders reliably on all devices.
 */
object PixeloidTextRenderer {

    private val typefaceCache = ConcurrentHashMap<PixeloidFont, Typeface>()

    fun render(
        context: Context,
        text: String,
        font: PixeloidFont,
        textSizeDp: Float,
        @ColorInt color: Int,
        maxWidthDp: Float? = null,
        minTextSizeDp: Float = 10f,
    ): Bitmap {
        return renderWithMetrics(
            context = context,
            text = text,
            font = font,
            textSizeDp = textSizeDp,
            color = color,
            maxWidthDp = maxWidthDp,
            minTextSizeDp = minTextSizeDp,
        ).bitmap
    }

    /**
     * Renders text and returns the vertical bounds of the reference glyph (default '$') inside
     * the bitmap so companion graphics (like the sparkline) can match its exact visual height.
     */
    fun renderWithMetrics(
        context: Context,
        text: String,
        font: PixeloidFont,
        textSizeDp: Float,
        @ColorInt color: Int,
        maxWidthDp: Float? = null,
        minTextSizeDp: Float = 10f,
        referenceGlyph: String = "$",
    ): RenderedTextBitmap {
        val safeText = text.ifEmpty { " " }
        val metrics = context.resources.displayMetrics
        val typeface = getTypeface(context, font)

        var sizePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, textSizeDp, metrics)
        val minSizePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, minTextSizeDp, metrics)
        val maxWidthPx = maxWidthDp?.let {
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, it, metrics)
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.color = color
            this.textSize = sizePx
            this.textAlign = Paint.Align.LEFT
            this.isSubpixelText = false
        }

        if (maxWidthPx != null && maxWidthPx > 0f) {
            var measured = paint.measureText(safeText)
            if (measured > maxWidthPx && sizePx > minSizePx) {
                val scale = (maxWidthPx / measured).coerceIn(0.1f, 1f)
                sizePx = (sizePx * scale).coerceAtLeast(minSizePx)
                paint.textSize = sizePx
                measured = paint.measureText(safeText)
                while (measured > maxWidthPx && sizePx > minSizePx) {
                    sizePx = (sizePx - 1f).coerceAtLeast(minSizePx)
                    paint.textSize = sizePx
                    measured = paint.measureText(safeText)
                }
            }
        }

        val fm = paint.fontMetrics
        val padPx = ceil(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1.5f, metrics)).toInt()
        val textWidth = ceil(paint.measureText(safeText)).toInt().coerceAtLeast(1)
        val textHeight = ceil(fm.descent - fm.ascent).toInt().coerceAtLeast(1)

        val width = (textWidth + padPx * 2).coerceAtMost(2048)
        val height = (textHeight + padPx * 2).coerceAtMost(512)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val baseline = padPx - fm.ascent
        canvas.drawText(safeText, padPx.toFloat(), baseline, paint)

        val bounds = Rect()
        paint.getTextBounds(referenceGlyph, 0, referenceGlyph.length, bounds)
        val glyphTop = (baseline + bounds.top).coerceIn(0f, height.toFloat())
        val glyphBottom = (baseline + bounds.bottom).coerceIn(glyphTop + 1f, height.toFloat())

        return RenderedTextBitmap(
            bitmap = bitmap,
            glyphTopPx = glyphTop,
            glyphBottomPx = glyphBottom,
        )
    }

    private fun getTypeface(context: Context, font: PixeloidFont): Typeface {
        return typefaceCache.getOrPut(font) {
            ResourcesCompat.getFont(context, font.resId) ?: Typeface.MONOSPACE
        }
    }
}
