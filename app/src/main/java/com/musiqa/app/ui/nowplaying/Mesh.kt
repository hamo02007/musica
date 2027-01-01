package com.musiqa.app.ui.nowplaying

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.musiqa.app.data.ArtColors
import com.musiqa.app.ui.theme.LocalFx

/**
 * الخلفية الشبكية (Z4): أربع بقع بألوان الغلاف تتحرك ببطء (19–28 ثانية)، بلا فلتر تمويه.
 * تتوقف إذا كانت الشاشة مغلقة أو في الوضع الخفيف أو عند تقليل الحركة.
 */
@Composable
fun MeshBackground(colors: ArtColors, animate: Boolean, modifier: Modifier = Modifier) {
    val fx = LocalFx.current
    val c1 by animateColorAsState(colors.c1, tween(800), label = "m1")
    val c2 by animateColorAsState(colors.c2, tween(800), label = "m2")
    val c3 by animateColorAsState(colors.c3, tween(800), label = "m3")
    val c4 by animateColorAsState(colors.c4, tween(800), label = "m4")
    val base by animateColorAsState(colors.ink, tween(800), label = "mb")
    val run = animate && fx.meshAnimated
    if (run) {
        val tr = rememberInfiniteTransition(label = "mesh")
        val t1 by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Reverse), label = "t1")
        val t2 by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Reverse), label = "t2")
        val t3 by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(19000, easing = LinearEasing), RepeatMode.Reverse), label = "t3")
        val t4 by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(28000, easing = LinearEasing), RepeatMode.Reverse), label = "t4")
        Canvas(modifier.fillMaxSize()) { drawMesh(base, c1, c2, c3, c4, { t1 }, { t2 }, { t3 }, { t4 }) }
    } else {
        Canvas(modifier.fillMaxSize()) { drawMesh(base, c1, c2, c3, c4, { .3f }, { .6f }, { .5f }, { .2f }) }
    }
}

private fun DrawScope.drawMesh(
    base: Color, c1: Color, c2: Color, c3: Color, c4: Color,
    t1: () -> Float, t2: () -> Float, t3: () -> Float, t4: () -> Float,
) {
    drawRect(base)
    val w = size.width
    val h = size.height
    val r = maxOf(w, h) * .62f
    fun blob(c: Color, x: Float, y: Float, rr: Float) {
        drawCircle(Brush.radialGradient(listOf(c.copy(alpha = .95f), c.copy(alpha = 0f)), Offset(x, y), rr), rr, Offset(x, y))
    }
    blob(c1, w * (.15f + .35f * t1()), h * (.12f + .18f * t2()), r)
    blob(c2, w * (.95f - .40f * t2()), h * (.30f + .20f * t3()), r * .9f)
    blob(c3, w * (.20f + .45f * t3()), h * (.78f - .20f * t4()), r)
    blob(c4, w * (.90f - .35f * t4()), h * (.85f - .15f * t1()), r * .85f)
    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .10f), Color.Black.copy(alpha = .38f))))
}
