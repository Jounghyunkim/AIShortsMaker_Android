package com.shortsmaker.app.media

import androidx.annotation.OptIn
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import com.shortsmaker.app.domain.model.VisualFilter

/**
 * Maps domain [VisualFilter] presets to both Media3 OpenGL [Effect] chains (for Transformer
 * export & ExoPlayer preview) and Compose [ColorFilter] matrices (for real-time image preview).
 */
object VisualFilterEffects {

    @OptIn(UnstableApi::class)
    fun toMedia3Effects(filter: VisualFilter): List<Effect> = when (filter) {
        VisualFilter.NONE -> emptyList()

        VisualFilter.VIVID -> listOf(
            HslAdjustment.Builder()
                .adjustSaturation(28f)
                .adjustLightness(4f)
                .build(),
            Contrast(0.15f)
        )

        VisualFilter.WARM -> listOf(
            RgbAdjustment.Builder()
                .setRedScale(1.14f)
                .setGreenScale(1.04f)
                .setBlueScale(0.88f)
                .build(),
            HslAdjustment.Builder()
                .adjustSaturation(10f)
                .build()
        )

        VisualFilter.COOL -> listOf(
            RgbAdjustment.Builder()
                .setRedScale(0.88f)
                .setGreenScale(1.02f)
                .setBlueScale(1.16f)
                .build(),
            Contrast(0.10f)
        )

        VisualFilter.VINTAGE -> listOf(
            RgbAdjustment.Builder()
                .setRedScale(1.12f)
                .setGreenScale(1.02f)
                .setBlueScale(0.82f)
                .build(),
            HslAdjustment.Builder()
                .adjustSaturation(-22f)
                .adjustLightness(5f)
                .build(),
            Contrast(-0.08f)
        )

        VisualFilter.MONO -> listOf(
            RgbFilter.createGrayscaleFilter(),
            Contrast(0.22f)
        )

        VisualFilter.DRAMATIC -> listOf(
            HslAdjustment.Builder()
                .adjustSaturation(-10f)
                .adjustLightness(-4f)
                .build(),
            Contrast(0.32f)
        )
    }

    fun toComposeColorFilter(filter: VisualFilter): ColorFilter? = when (filter) {
        VisualFilter.NONE -> null

        VisualFilter.VIVID -> ColorFilter.colorMatrix(
            ColorMatrix().apply { setToSaturation(1.32f) }
        )

        VisualFilter.WARM -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    1.14f, 0f, 0f, 0f, 8f,
                    0f, 1.04f, 0f, 0f, 2f,
                    0f, 0f, 0.88f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )

        VisualFilter.COOL -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.88f, 0f, 0f, 0f, -6f,
                    0f, 1.02f, 0f, 0f, 0f,
                    0f, 0f, 1.16f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )

        VisualFilter.VINTAGE -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    1.08f, 0.08f, 0.04f, 0f, 8f,
                    0.04f, 0.98f, 0.04f, 0f, 4f,
                    0.02f, 0.04f, 0.80f, 0f, 2f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )

        VisualFilter.MONO -> ColorFilter.colorMatrix(
            ColorMatrix().apply { setToSaturation(0f) }
        )

        VisualFilter.DRAMATIC -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    1.22f, 0f, 0f, 0f, -20f,
                    0f, 1.22f, 0f, 0f, -20f,
                    0f, 0f, 1.22f, 0f, -20f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
}
