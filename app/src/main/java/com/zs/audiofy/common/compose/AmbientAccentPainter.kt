package com.zs.audiofy.common.compose

import android.graphics.BlurMaskFilter
import androidx.annotation.FloatRange
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.painter.Painter

/**
 * A [Painter] that fills its bounds with [background] and draws a soft [accent]
 * glow that is strongest at the edges and fades inward, like ambient light.
 *
 * The glow is a blurred stroke centered on the bounds edge, so only its inner
 * half is visible. That gives full accent color at the edge and a gradual fade
 * toward the center. It has no intrinsic size, so it fills whatever bounds it's given.
 *
 * Usage:
 * ```
 * val painter = remember(background, accent) {
 *     AmbientAccentPainter(background, accent, thickness = 0.6f, softness = 200f)
 * }
 * Image(
 *     painter = painter,
 *     contentDescription = null,
 *     modifier = Modifier.size(200.dp).clip(RoundedCornerShape(24.dp))
 * )
 * ```
 *
 * @param background Solid color filling the whole area; visible where the glow has faded out.
 * @param accent Color of the glow at the edges.
 * @param thickness How far the glow reaches inward, in 0..1. It is a fraction of half
 * the smaller dimension, so 0 draws no glow and 1 reaches the center of a square.
 * @param softness Blur radius in pixels, >= 0. Higher values give a longer, smoother
 * fade. 0 gives a hard-edged band. This is raw pixels, so convert from dp at the
 * call site if you want density independence.
 * @param roundness Corner radius as a fraction of the smaller dimension, in 0..1.
 * 0 gives square corners. Values from 0.5 up all look fully rounded (pill or circle),
 * because the radius is capped at half the side.
 * @param clip If true, nothing is drawn outside the bounds. The glow is centered on
 * the edge, so its outer half and blur would otherwise spill past the bounds.
 * `Image` already clips to bounds, but `Modifier.paint` and direct drawing don't,
 * so set this to true there (or clip the component yourself).
 */
class AmbientAccentPainter(
    private val background: Color,
    private val accent: Color,
    @FloatRange(from = 0.0, to = 1.0)
    private val thickness: Float = 0.4f,
    @FloatRange(from = 0.0)
    private val softness: Float = 200f,
    @FloatRange(from = 0.0, to = 1.0)
    private val roundness: Float = 0.3f,
    private val clip: Boolean = false
) : Painter() {

    init {
        // @FloatRange only lints literals, so these catch computed values at runtime
        require(thickness in 0f..1f) { "thickness must be in 0..1, was $thickness" }
        require(softness >= 0f) { "softness must be >= 0, was $softness" }
        require(roundness in 0f..1f) { "roundness must be in 0..1, was $roundness" }
    }

    /**
     * Stroke paint reused across frames to avoid allocating in [onDraw].
     * Softness never changes for an instance, so the blur filter is built once.
     * BlurMaskFilter throws for a radius <= 0, hence null for "no blur".
     */
    private val paint = Paint().apply {
        isAntiAlias = true
        style = PaintingStyle.Stroke
    }.also {
        it.nativePaint.maskFilter =
            if (softness > 0f) BlurMaskFilter(softness, BlurMaskFilter.Blur.NORMAL) else null
    }

    /** Alpha requested by the caller (e.g. `Image(alpha = ...)`), applied in [onDraw]. */
    private var alpha = 1f

    /** No natural size, so the painter fills whatever bounds it's given. */
    override val intrinsicSize: Size get() = Size.Unspecified

    /**
     * Called by Image, Modifier.paint, etc. when the caller sets an alpha.
     * Returning true tells them we handle it, so they don't need to wrap us in a layer.
     */
    override fun applyAlpha(alpha: Float): Boolean {
        this.alpha = alpha
        return true
    }

    override fun DrawScope.onDraw() {
        // Layer 1: the solid background across the whole area
        drawRect(color = background, alpha = alpha)

        // The stroke is centered on the bounds edge, so only its inner half is visible.
        // Using the full min dimension here means `thickness = 1` still reaches the
        // center (visible depth = thickness * half the smaller side).
        val strokePx = size.minDimension * thickness
        if (strokePx <= 0f) return // no glow, background only

        // Multiply the accent's own alpha by the caller's alpha
        paint.color = accent.copy(alpha = accent.alpha * alpha)
        paint.strokeWidth = strokePx

        // The path is the bounds edge itself, so no inset adjustment is needed.
        // Radii above half the side are capped by the canvas, hence 0.5+ looks fully round.
        val corner = size.minDimension * roundness

        // Layer 2: the blurred accent stroke
        if (clip) {
            // Keep the outer half of the stroke and its blur inside the bounds
            clipRect { drawGlow(corner) }
        } else {
            drawGlow(corner)
        }
    }

    /**
     * Draws the blurred stroke along the bounds edge. Goes through the raw canvas
     * because DrawScope.drawRoundRect doesn't accept a custom Paint with a MaskFilter.
     */
    private fun DrawScope.drawGlow(corner: Float) {
        drawIntoCanvas { canvas ->
            canvas.drawRoundRect(
                left = 0f, top = 0f,
                right = size.width, bottom = size.height,
                radiusX = corner, radiusY = corner,
                paint = paint
            )
        }
    }
}