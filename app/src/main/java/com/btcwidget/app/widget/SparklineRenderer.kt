package com.btcwidget.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.TypedValue
import androidx.annotation.ColorInt
import com.btcwidget.app.data.SparklineNormalizer

/**
 * Renders a crisp 24h intraday sparkline bitmap whose horizontal width matches the rendered price
 * number and whose vertical span aligns with the '$' glyph height inside the price row bitmap.
 */
object SparklineRenderer {

    fun render(
        context: Context,
        prices: List<Double>,
        widthPx: Int,
        totalHeightPx: Int,
        drawTopPx: Float,
        drawBottomPx: Float,
        @ColorInt lineColor: Int,
    ): Bitmap? {
        val normalized = SparklineNormalizer.normalize(prices)
        if (normalized.size < 2) return null

        val safeWidth = widthPx.coerceIn(16, 2048)
        val safeHeight = totalHeightPx.coerceIn(12, 512)
        val metrics = context.resources.displayMetrics
        val strokePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1.75f, metrics)
        val dotRadiusPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 2.0f, metrics)

        val leftX = dotRadiusPx + strokePx * 0.5f
        val rightX = (safeWidth - dotRadiusPx - strokePx * 0.5f).coerceAtLeast(leftX + 1f)
        val topY = (drawTopPx + strokePx * 0.5f).coerceIn(0f, safeHeight - 2f)
        val bottomY = (drawBottomPx - strokePx * 0.5f).coerceIn(topY + 1f, safeHeight.toFloat())
        val drawHeight = bottomY - topY
        val drawWidth = rightX - leftX

        val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val linePath = Path()
        val fillPath = Path()
        val lastIdx = normalized.lastIndex

        var endX = leftX
        var endY = bottomY

        normalized.forEachIndexed { index, norm ->
            val x = leftX + (index.toFloat() / lastIdx) * drawWidth
            val y = bottomY - norm * drawHeight
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, bottomY)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (index == lastIdx) {
                endX = x
                endY = y
            }
        }
        fillPath.lineTo(endX, bottomY)
        fillPath.close()

        val fillTopColor = Color.argb(
            64,
            Color.red(lineColor),
            Color.green(lineColor),
            Color.blue(lineColor),
        )
        val fillBottomColor = Color.argb(
            0,
            Color.red(lineColor),
            Color.green(lineColor),
            Color.blue(lineColor),
        )
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f,
                topY,
                0f,
                bottomY,
                fillTopColor,
                fillBottomColor,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(fillPath, fillPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = lineColor
            strokeWidth = strokePx
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(linePath, strokePaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = lineColor
        }
        canvas.drawCircle(endX, endY, dotRadiusPx, dotPaint)

        return bitmap
    }
}
