package com.shortsmaker.app.media

import android.graphics.Matrix
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.MatrixTransformation
import com.shortsmaker.app.domain.model.MotionEffect

/**
 * GPU-accelerated camera motion effect for Media3 Transformer.
 * Operates in Media3 normalized device coordinates [-1, 1] centered at (0, 0).
 */
@UnstableApi
class MotionMatrixTransformation(
    private val effect: MotionEffect,
    private val durationMs: Long
) : MatrixTransformation {

    private val matrix = Matrix()
    private val durationUs = (durationMs.coerceAtLeast(500L)) * 1_000L

    override fun getMatrix(presentationTimeUs: Long): Matrix {
        val progress = (presentationTimeUs.coerceAtLeast(0L).toFloat() / durationUs.toFloat())
            .coerceIn(0f, 1f)
        // Smooth ease-in-out curve
        val eased = progress * progress * (3f - 2f * progress)

        matrix.reset()
        when (effect) {
            MotionEffect.NONE -> Unit

            MotionEffect.ZOOM_IN -> {
                val scale = 1.0f + (0.16f * eased)
                matrix.setScale(scale, scale)
            }

            MotionEffect.ZOOM_OUT -> {
                val scale = 1.16f - (0.16f * eased)
                matrix.setScale(scale, scale)
            }

            MotionEffect.PAN_LEFT -> {
                val scale = 1.16f
                val tx = 0.07f - (0.14f * eased)
                matrix.setScale(scale, scale)
                matrix.postTranslate(tx, 0f)
            }

            MotionEffect.PAN_RIGHT -> {
                val scale = 1.16f
                val tx = -0.07f + (0.14f * eased)
                matrix.setScale(scale, scale)
                matrix.postTranslate(tx, 0f)
            }

            MotionEffect.KEN_BURNS -> {
                val scale = 1.05f + (0.15f * eased)
                val tx = -0.04f + (0.08f * eased)
                val ty = -0.025f + (0.05f * eased)
                matrix.setScale(scale, scale)
                matrix.postTranslate(tx, ty)
            }
        }
        return matrix
    }
}
