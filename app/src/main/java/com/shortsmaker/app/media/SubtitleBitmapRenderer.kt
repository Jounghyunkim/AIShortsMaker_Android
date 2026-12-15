package com.shortsmaker.app.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.shortsmaker.app.domain.model.SubtitleFontStyle
import com.shortsmaker.app.domain.model.SubtitleStyle
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

/**
 * Renders high-DPI Korean/CJK-friendly styled subtitle bitmaps for Media3 BitmapOverlay.
 */
@Singleton
class SubtitleBitmapRenderer @Inject constructor() {

    fun renderSubtitleBitmap(
        text: String,
        style: SubtitleStyle,
        canvasWidthPx: Int = 920
    ): Bitmap {
        val cleanText = text.trim()
        val fontSizePx = (style.fontSizeSp * 2.4f).coerceIn(36f, 112f)
        val typeface = resolveTypeface(style.fontStyle)

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.textColorHex.toInt()
            textSize = fontSizePx
            this.typeface = typeface
            setShadowLayer(8f, 0f, 4f, Color.argb(180, 0, 0, 0))
        }

        val strokePaint = TextPaint(fillPaint).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = (fontSizePx * 0.14f).coerceIn(5f, 14f)
            strokeJoin = Paint.Join.ROUND
            color = style.strokeColorHex.toInt()
            clearShadowLayer()
        }

        val horizontalPadding = 44
        val verticalPadding = 28
        val maxTextWidth = (canvasWidthPx - horizontalPadding * 2).coerceAtLeast(320)

        val fillLayout = StaticLayout.Builder.obtain(
            cleanText, 0, cleanText.length, fillPaint, maxTextWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(10f, 1.15f)
            .setIncludePad(true)
            .build()

        val strokeLayout = StaticLayout.Builder.obtain(
            cleanText, 0, cleanText.length, strokePaint, maxTextWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(10f, 1.15f)
            .setIncludePad(true)
            .build()

        var maxLineWidth = 0f
        for (i in 0 until fillLayout.lineCount) {
            maxLineWidth = maxOf(maxLineWidth, fillLayout.getLineWidth(i))
        }

        val contentWidth = ceil(maxLineWidth).toInt().coerceAtLeast(120)
        val bitmapWidth = (contentWidth + horizontalPadding * 2).coerceAtMost(canvasWidthPx)
        val bitmapHeight = (fillLayout.height + verticalPadding * 2).coerceAtLeast(80)

        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (style.backgroundBox) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(168, 12, 14, 22)
                this.style = Paint.Style.FILL
            }
            val rect = RectF(4f, 4f, bitmapWidth - 4f, bitmapHeight - 4f)
            canvas.drawRoundRect(rect, 30f, 30f, bgPaint)
        }

        canvas.save()
        val dx = (bitmapWidth - maxTextWidth) / 2f
        canvas.translate(dx, verticalPadding.toFloat())
        strokeLayout.draw(canvas)
        fillLayout.draw(canvas)
        canvas.restore()

        return bitmap
    }

    private fun resolveTypeface(fontStyle: SubtitleFontStyle): Typeface = when (fontStyle) {
        SubtitleFontStyle.BOLD_SANS -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        SubtitleFontStyle.SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
        SubtitleFontStyle.MONOSPACE -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        SubtitleFontStyle.IMPACT -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
}
