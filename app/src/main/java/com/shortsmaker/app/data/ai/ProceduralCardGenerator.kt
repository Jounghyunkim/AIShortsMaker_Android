package com.shortsmaker.app.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Generates clean 9:16 (1080x1920) procedural studio backdrop images locally
 * when offline or when a Gemini API key has not been configured yet.
 */
@Singleton
class ProceduralCardGenerator @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val palettes = listOf(
        Triple(0xFF141E30.toInt(), 0xFF243B55.toInt(), 0xFFFF2E54.toInt()),
        Triple(0xFF1A103C.toInt(), 0xFF3E1F6B.toInt(), 0xFF00E5FF.toInt()),
        Triple(0xFF0F2027.toInt(), 0xFF203A43.toInt(), 0xFFFFB703.toInt()),
        Triple(0xFF2B1055.toInt(), 0xFF7597DE.toInt(), 0xFFFF5E7E.toInt()),
        Triple(0xFF191923.toInt(), 0xFF2C2C3E.toInt(), 0xFF06D6A0.toInt()),
        Triple(0xFF2C0E1E.toInt(), 0xFF5D1D3B.toInt(), 0xFFFF9F1C.toInt())
    )

    suspend fun generateBackdropImage(
        sceneIndex: Int,
        seedText: String
    ): Uri = withContext(Dispatchers.IO) {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val palette = palettes[abs(sceneIndex + seedText.hashCode()) % palettes.size]
        val (topColor, bottomColor, accentColor) = palette

        // 1. Deep vertical gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                topColor, bottomColor, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Ambient glowing orbs for visual depth during Ken Burns motion
        val glow1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.25f, height * 0.3f, width * 0.65f,
                Color.argb(120, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(width * 0.25f, height * 0.3f, width * 0.65f, glow1)

        val glow2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.82f, height * 0.72f, width * 0.58f,
                Color.argb(90, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(width * 0.82f, height * 0.72f, width * 0.58f, glow2)

        // 3. Subtle editorial grid & scene badge rings
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(38, 255, 255, 255)
        }
        canvas.drawCircle(width * 0.5f, height * 0.44f, 260f, ringPaint)
        canvas.drawCircle(width * 0.5f, height * 0.44f, 380f, ringPaint)

        val outDir = File(context.filesDir, "generated_media").apply { mkdirs() }
        val outFile = File(outDir, "card_${sceneIndex}_${UUID.randomUUID()}.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 92, fos)
        }
        bitmap.recycle()
        Uri.fromFile(outFile)
    }
}
