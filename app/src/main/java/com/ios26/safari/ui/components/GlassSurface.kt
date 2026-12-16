package com.ios26.safari.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ios26.safari.ui.theme.GlassTintDark
import com.ios26.safari.ui.theme.GlassTintLight

/**
 * Liquid Glass 液态玻璃统一容器（iOS 26 观感强化版）。
 *
 * 四层结构（自底向上）：
 *  1. 模糊背景层 [GlassBackgroundView]：API 31+ 用 [RenderEffect.createBlurEffect] 真高斯模糊，
 *     API 31 以下回落 [GlassBitmapUtils] 预模糊位图，使网页内容透过材质隐约可见。
 *  2. 折射高光层：顶部白色高光渐变 + 底部内阴影，模拟玻璃边缘的折射与厚度。
 *  3. 描边层：1dp 半透明白边，保持锐利的玻璃轮廓。
 *  4. 内容层：调用方内容，统一裁剪到相同形状。
 *
 * 工具栏、地址栏、菜单弹层、标签卡片、药丸全部复用本组件，保证材质一致。
 *
 * @param tint 玻璃着色（浅色/深色），默认按系统深浅选择。
 * @param alpha 着色透明度，Safari 玻璃通常 0.10~0.20。
 * @param blurRadius 高斯模糊半径（px）。
 * @param cornerRadius 圆角，与 [shape] 建议保持一致。
 * @param specular 是否绘制折射高光，页面大面积卡片可关闭以降低开销。
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    cornerRadius: Dp = 22.dp,
    tint: Color? = null,
    alpha: Float = 0.16f,
    blurRadius: Float = 18f,
    borderColor: Color = Color.White,
    borderAlpha: Float = 0.28f,
    borderWidth: Dp = 1.dp,
    specular: Boolean = true,
    clipContent: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val resolvedTint = tint ?: if (isDark) GlassTintDark else GlassTintLight
    val radiusPx = with(LocalContext.current.resources.displayMetrics) { cornerRadius.value * density }

    Box(
        modifier = modifier
            .clip(shape)
            .border(borderWidth, borderColor.copy(alpha = borderAlpha), shape)
            .then(
                if (specular) {
                    Modifier.drawBehind {
                        val w = size.width
                        val h = size.height
                        // 顶部高光：模拟光线从上方折射
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.20f),
                                    Color.White.copy(alpha = 0.04f),
                                    Color.Transparent,
                                ),
                                startY = 0f,
                                endY = h * 0.75f,
                            ),
                        )
                        // 底部内阴影：增加玻璃厚度感
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.05f),
                                ),
                                startY = h * 0.55f,
                                endY = h,
                            ),
                        )
                        // 左上斜向折射亮带
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent),
                                start = Offset(0f, 0f),
                                end = Offset(w, h),
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(w.coerceAtMost(h), h.coerceAtMost(w)),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                } else Modifier,
            ),
    ) {
        AndroidView(
            factory = { GlassBackgroundView(it) },
            update = { view ->
                view.configure(
                    cornerRadiusPx = radiusPx,
                    blurRadiusPx = blurRadius,
                    colorArgb = AndroidColor.argb(
                        (alpha * 255).toInt().coerceIn(0, 255),
                        (resolvedTint.red * 255).toInt(),
                        (resolvedTint.green * 255).toInt(),
                        (resolvedTint.blue * 255).toInt(),
                    ),
                )
            },
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = if (clipContent) Modifier.matchParentSize().clip(shape) else Modifier.matchParentSize(),
            content = content,
        )
    }
}

/**
 * 承载玻璃背景的自定义 View。
 * - API >= 31：给自身设置 [RenderEffect] 高斯模糊。
 * - API < 31：onSizeChanged 时生成预模糊位图，onDraw 直接绘制。
 */
internal class GlassBackgroundView(context: Context) : View(context) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    private var cornerRadiusPx: Float = 24f
    private var blurRadiusPx: Float = 18f
    private var colorArgb: Int = AndroidColor.argb(40, 255, 255, 255)
    private var fallbackBitmap: Bitmap? = null

    init {
        setWillNotDraw(false)
    }

    fun configure(cornerRadiusPx: Float, blurRadiusPx: Float, colorArgb: Int) {
        val sizeChanged = this.cornerRadiusPx != cornerRadiusPx ||
            this.blurRadiusPx != blurRadiusPx ||
            this.colorArgb != colorArgb
        this.cornerRadiusPx = cornerRadiusPx
        this.blurRadiusPx = blurRadiusPx
        this.colorArgb = colorArgb
        fillPaint.color = colorArgb
        configureSheen()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            applyRenderEffect(blurRadiusPx)
        } else if (sizeChanged || fallbackBitmap == null) {
            rebuildFallback()
        }
        invalidate()
    }

    /** 原生层再叠一层极淡的线性折射高光，使低版本也有玻璃厚度感。 */
    private fun configureSheen() {
        sheenPaint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat().coerceAtLeast(1f),
            intArrayOf(
                AndroidColor.argb(28, 255, 255, 255),
                AndroidColor.TRANSPARENT,
                AndroidColor.argb(12, 0, 0, 0),
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun applyRenderEffect(radius: Float) {
        // 显式调用 View#setRenderEffect（API 31+），避免 Kotlin 合成属性 renderEffect 解析失败。
        // 这是 API 31+ 真高斯模糊的唯一实现，保留不可删除；非实验性 Compose API。
        setRenderEffect(
            RenderEffect.createBlurEffect(
                radius.coerceIn(1f, 64f),
                radius.coerceIn(1f, 64f),
                Shader.TileMode.CLAMP,
            )
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        configureSheen()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            rebuildFallback()
        }
    }

    private fun rebuildFallback() {
        fallbackBitmap = GlassBitmapUtils.createFallbackGlassBitmap(
            width = width,
            height = height,
            cornerRadiusPx = cornerRadiusPx,
            blurRadiusPx = blurRadiusPx,
            colorArgb = colorArgb,
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        val safeCorner = cornerRadiusPx.coerceAtMost(minOf(rect.width(), rect.height()) / 2f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            canvas.drawRoundRect(rect, safeCorner, safeCorner, fillPaint)
        } else {
            fallbackBitmap?.let { bitmap ->
                canvas.drawBitmap(bitmap, null, rect, null)
            } ?: run {
                canvas.drawRoundRect(rect, safeCorner, safeCorner, fillPaint)
            }
        }
        canvas.drawRoundRect(rect, safeCorner, safeCorner, sheenPaint)
    }
}
