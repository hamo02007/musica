package com.musiqa.app.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.musiqa.app.ui.GlassStyle
import com.musiqa.app.ui.LocalLook
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalFx

/**
 * مصدر الخلفية للزجاج الحي: يسجّل محتوى الصفحة في طبقة رسم واحدة،
 * وتعيد عناصر الكروم رسم الجزء الواقع خلفها بعد تمويهه (API 31+).
 */
@Stable
class Backdrop {
    var layer: GraphicsLayer? = null
    var origin: Offset = Offset.Zero
    var version by mutableIntStateOf(0)
}

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

fun Modifier.backdropSource(b: Backdrop): Modifier = composed {
    val layer = rememberGraphicsLayer()
    b.layer = layer
    this
        .onGloballyPositioned { b.origin = it.positionInRoot() }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            b.version++
        }
}

private fun glassEffect(radiusPx: Float, saturation: Float): androidx.compose.ui.graphics.RenderEffect? {
    if (Build.VERSION.SDK_INT < 31) return null
    val blur = RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
    val cm = ColorMatrix().apply { setSaturation(saturation) }
    val sat = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm))
    return RenderEffect.createChainEffect(sat, blur).asComposeRenderEffect()
}

/**
 * وصفة الزجاج (DESIGN_SYSTEM §6): تعبئة + تمويه وتشبع + حافة ضوء + ظل مزدوج.
 * النمط من الإعدادات:
 *  - زجاج سائل: تمويه حي + تشبع 190% + تكبير عدسي خفيف للخلفية + حافة ضوء قطرية + لمعة علوية.
 *  - زجاج مصنفر (Glassmorphism): تمويه حي + تشبع 145% + طبقة صقيع بيضاء + حافة منتظمة.
 *  - معتم: سطح مصمت بلا تمويه.
 * [live] = true فقط لطبقات Z3. الضبابية الحقيقية تحتاج Android 12+ وتتوقف في الوضع الخفيف
 * أو عند تقليل الشفافية أو عند إطفائها من الإعدادات، ويبقى شكل الزجاج بتعبئة أكثف.
 */
fun Modifier.glass(
    shape: Shape,
    fill: Color,
    live: Boolean = true,
    blur: Dp = 24.dp,
    shadow: Boolean = true,
    elevation: Dp = 14.dp,
): Modifier = composed {
    val fx = LocalFx.current
    val c = LocalColors.current
    val look = LocalLook.current
    val b = LocalBackdrop.current
    val density = LocalDensity.current
    val style = look.glass
    val opaque = fx.reduceTransparency || fx.perf == com.musiqa.app.data.PerfMode.Lite || style == GlassStyle.Solid
    val useLive = live && !opaque && look.realBlur && fx.liveBlur && b != null
    val liquid = style == GlassStyle.Liquid
    val rimTop = c.rim
    val rimBottom = if (c.dark) Color.White.copy(alpha = .04f) else Color.White.copy(alpha = .25f)
    val solid = if (opaque) c.bg2 else if (useLive) fill else fill.copy(alpha = (fill.alpha + .2f).coerceAtMost(.96f))
    val blurPx = with(density) { (if (blur == 24.dp) look.blurDp else blur).toPx() }
    var pos = Offset.Zero
    val base = if (shadow) this.shadow(elevation, shape, clip = false, ambientColor = Color.Black.copy(alpha = .18f), spotColor = Color.Black.copy(alpha = .34f)) else this
    base
        .onGloballyPositioned { pos = it.positionInRoot() }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val clip = Path().apply {
                when (outline) {
                    is Outline.Rectangle -> addRect(outline.rect)
                    is Outline.Rounded -> addRoundRect(outline.roundRect)
                    is Outline.Generic -> addPath(outline.path)
                }
            }
            val gl = if (useLive) obtainGraphicsLayer() else null
            val effect = if (useLive) glassEffect(blurPx, if (liquid) 1.9f else 1.45f) else null
            val rimV = Brush.verticalGradient(listOf(rimTop, rimBottom))
            // حافة ضوء قطرية (سائل): أسطع عند الحافة العلوية ثم تخفت وتعود خفيفًا أسفل
            val hi = if (c.dark) .55f else .85f
            val rimLiquid = Brush.linearGradient(
                0f to Color.White.copy(alpha = hi),
                .35f to Color.White.copy(alpha = .06f),
                .7f to Color.White.copy(alpha = .03f),
                1f to Color.White.copy(alpha = hi * .35f),
                start = Offset(0f, 0f), end = Offset(size.width * .6f, size.height),
            )
            val sheen = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (c.dark) .10f else .22f),
                .45f to Color.Transparent,
                1f to Color.Transparent,
            )
            val frost = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (c.dark) .07f else .16f), Color.White.copy(alpha = if (c.dark) .03f else .08f)),
            )
            val rimFrost = Color.White.copy(alpha = if (c.dark) .20f else .55f)
            onDrawBehind {
                if (gl != null && b != null) {
                    @Suppress("UNUSED_VARIABLE") val v = b.version
                    val src = b.layer
                    if (src != null) {
                        gl.renderEffect = effect
                        gl.record {
                            // الزجاج السائل يكبّر ما خلفه قليلًا كأنه عدسة
                            scale(if (liquid) 1.06f else 1f, center) {
                                translate(b.origin.x - pos.x, b.origin.y - pos.y) { drawLayer(src) }
                            }
                        }
                        clipPath(clip) { drawLayer(gl) }
                    }
                }
                drawOutline(outline, solid)
                when {
                    opaque -> drawOutline(outline, c.sep, style = Stroke(width = 1.dp.toPx()))
                    liquid -> {
                        drawOutline(outline, sheen)
                        drawOutline(outline, rimLiquid, style = Stroke(width = 1.dp.toPx()))
                    }
                    else -> {
                        drawOutline(outline, frost)
                        drawOutline(outline, rimFrost, style = Stroke(width = .75.dp.toPx()))
                        drawOutline(outline, rimV, style = Stroke(width = .5.dp.toPx()))
                    }
                }
            }
        }
}
