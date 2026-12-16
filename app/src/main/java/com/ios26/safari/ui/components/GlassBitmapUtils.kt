package com.ios26.safari.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.BlurMaskFilter
import kotlin.math.max

/**
 * API 31 以下毛玻璃降级工具。
 * 使用 [BlurMaskFilter]（自 API 1 起可用）预生成一张"已模糊"的着色位图，
 * 由 [GlassBackgroundView] 直接绘制，从而在低版本上逼近 RenderEffect 的高斯模糊观感。
 */
internal object GlassBitmapUtils {

    /**
     * 生成一张带圆角、经预模糊的半透明玻璃位图。
     * 采用离屏 Canvas + BlurMaskFilter，避免 RenderScript（已废弃）与第三方依赖。
     */
    fun createFallbackGlassBitmap(
        width: Int,
        height: Int,
        cornerRadiusPx: Float,
        blurRadiusPx: Float,
        colorArgb: Int,
    ): Bitmap? {
        if (width <= 0 || height <= 0) return null
        val w = max(width, 2)
        val h = max(height, 2)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            val safeBlur = blurRadiusPx.coerceIn(1f, 40f)
            maskFilter = BlurMaskFilter(safeBlur, BlurMaskFilter.Blur.NORMAL)
        }
        // 内缩 blur 半径，避免模糊边缘被位图边界裁切
        val inset = blurRadiusPx * 0.6f
        val rect = RectF(inset, inset, w - inset, h - inset)
        val safeCorner = cornerRadiusPx.coerceAtMost(minOf(rect.width(), rect.height()) / 2f)
        canvas.drawRoundRect(rect, safeCorner, safeCorner, paint)
        return bitmap
    }
}
