package com.musiqa.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.Art
import com.musiqa.app.data.ArtRef
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.Haptics
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalFx
import com.musiqa.app.ui.theme.T
import kotlinx.coroutines.launch

// ---------------- النص ----------------
@Composable
fun Txt(
    text: String,
    style: TextStyle,
    color: Color = LocalColors.current.text,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    align: TextAlign = TextAlign.Start,
) {
    BasicText(
        text = text,
        style = style.copy(color = color, textAlign = align),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** عنوان طويل يتحرك أفقيًا إذا لم يتسع، ويثبت عند تقليل الحركة. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MarqueeTxt(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    val rm = LocalFx.current.reduceMotion
    BasicText(
        text = text,
        style = style.copy(color = color, textAlign = align),
        maxLines = 1,
        overflow = if (rm) TextOverflow.Ellipsis else TextOverflow.Clip,
        modifier = if (rm) modifier else modifier.basicMarquee(iterations = Int.MAX_VALUE),
    )
}

// ---------------- الضغط (بلا Ripple) ----------------
/** ضغط بتصغير خفيف 0.96 ونابض عند الإفلات، مع تسمية للإتاحة. */
fun Modifier.press(
    label: String? = null,
    scaleTo: Float = .96f,
    haptic: Hap? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = this.then(
    Modifier.composedPress(label, scaleTo, haptic, enabled, onClick),
)

private fun Modifier.composedPress(label: String?, scaleTo: Float, haptic: Hap?, enabled: Boolean, onClick: () -> Unit): Modifier =
    androidx.compose.ui.composed {
        val ctx = LocalContext.current
        var pressed by remember { mutableStateOf(false) }
        val s by animateFloatAsState(if (pressed) scaleTo else 1f, com.musiqa.app.ui.theme.Motion.bouncy(), label = "press")
        this
            .graphicsLayer { scaleX = s; scaleY = s; alpha = if (enabled) 1f else .4f }
            .semantics {
                role = Role.Button
                if (label != null) contentDescription = label
                this.onClick(label) { if (enabled) onClick(); true }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = {
                        haptic?.let { Haptics.fire(ctx, it) }
                        onClick()
                    },
                )
            }
    }

// ---------------- الأغلفة ----------------
/** غلاف مولّد أصلي (تدرجات هندسية) للعناصر بلا صورة. */
fun Modifier.genArt(seed: Int): Modifier = drawBehind {
    val x = Art.pal(seed)
    when (((seed % 5) + 5) % 5) {
        0 -> {
            drawRect(Brush.linearGradient(listOf(x[0], x[2]), Offset(size.width * .3f, 0f), Offset(size.width * .7f, size.height)))
            drawCircle(x[1], radius = size.minDimension * .21f, center = Offset(size.width * .7f, size.height * .28f))
        }
        1 -> {
            drawRect(Brush.radialGradient(listOf(x[0], x[2]), Offset(size.width * .3f, size.height * .7f), size.maxDimension * .8f))
            drawRect(x[1], topLeft = Offset(0f, size.height * .47f), size = androidx.compose.ui.geometry.Size(size.width, size.height * .06f))
        }
        2 -> drawRect(Brush.sweepGradient(listOf(x[0], x[1], x[2], x[0]), Offset(size.width * .6f, size.height * .4f)))
        3 -> {
            drawRect(x[2])
            val step = size.minDimension / 8f
            var i = -size.height
            while (i < size.width) {
                drawLine(x[0], Offset(i, size.height), Offset(i + size.height, 0f), strokeWidth = step * .5f)
                i += step
            }
            drawCircle(x[1], radius = size.minDimension * .16f, center = center)
        }
        else -> {
            drawRect(x[2])
            drawRect(Brush.radialGradient(listOf(x[1], Color.Transparent), Offset(0f, size.height), size.maxDimension * .9f))
            drawRect(Brush.radialGradient(listOf(x[0], Color.Transparent), Offset(size.width, 0f), size.maxDimension * .8f))
        }
    }
}

/** صورة الغلاف: من الجهاز أو الرابط، مع غلاف مولّد إلى أن تصل الصورة أو إن لم توجد. */
@Composable
fun ArtImage(ref: ArtRef, modifier: Modifier, shape: Shape, sizeHint: Dp, fallbackIcon: Icon? = null) {
    val ctx = LocalContext.current
    val px = with(LocalDensity.current) { sizeHint.roundToPx() }
    var bmp by remember(ref.key) { mutableStateOf<Bitmap?>(Art.cached(ref, px)) }
    val alpha = remember(ref.key) { Animatable(if (bmp != null) 1f else 0f) }
    LaunchedEffect(ref.key, px) {
        if (bmp == null) {
            val b = Art.load(ctx, ref, px)
            if (b != null) {
                bmp = b
                launch { alpha.animateTo(1f, tween(220)) }
            }
        }
    }
    Box(modifier.clip(shape).genArt(ref.seed), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) {
            val ib = remember(b) { b.asImageBitmap() }
            Image(ib, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha.value })
        } else if (fallbackIcon != null) {
            Ic(fallbackIcon, Color.White.copy(alpha = .85f), size = (sizeHint * .3f).coerceAtMost(64.dp))
        }
    }
}

// ---------------- معادل الصوت ----------------
/** ثلاثة أعمدة تتحرك بـ scaleY فقط، وتتوقف عند الإيقاف أو تقليل الحركة. */
@Composable
fun EqBars(playing: Boolean, color: Color, modifier: Modifier = Modifier, h: Dp = 12.dp) {
    val rm = LocalFx.current.reduceMotion
    val tr = rememberInfiniteTransition(label = "eq")
    val a by tr.animateFloat(.3f, 1f, infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val b by tr.animateFloat(1f, .35f, infiniteRepeatable(tween(430, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    val c by tr.animateFloat(.5f, .95f, infiniteRepeatable(tween(610, easing = LinearEasing), RepeatMode.Reverse), label = "c")
    Row(modifier.height(h), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        listOf(0, 1, 2).forEach { i ->
            Box(
                Modifier.width(3.dp).fillMaxHeight()
                    .graphicsLayer {
                        val v = if (!playing || rm) listOf(.45f, .8f, .6f)[i] else when (i) { 0 -> a; 1 -> b; else -> c }
                        scaleY = v
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f)
                    }
                    .background(color, RoundedCornerShape(1.dp)),
            )
        }
    }
}

// ---------------- رؤوس الأقسام ----------------
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, sub: String? = null, onAll: (() -> Unit)? = null) {
    val c = LocalColors.current
    val base = modifier.fillMaxWidth().heightIn(min = 44.dp)
    Row(
        (if (onAll != null) base.press(label = "$title، عرض الكل", scaleTo = .98f, onClick = onAll) else base),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f, fill = false)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(title, T.title2)
                if (onAll != null) {
                    Spacer(Modifier.width(2.dp))
                    Ic(Icon.Chev, c.text2, 20.dp, stroke = 2.4f)
                }
            }
            if (sub != null) Txt(sub, T.footnote, c.text2)
        }
    }
}

/** زر دائري 44 بأيقونة ولون خلفية اختياري. */
@Composable
fun RoundBtn(icon: Icon, label: String, tint: Color, bg: Color = Color.Transparent, size: Dp = 44.dp, iconSize: Dp = 22.dp, modifier: Modifier = Modifier, haptic: Hap? = Hap.Light, onClick: () -> Unit) {
    Box(
        modifier.size(size).clip(CircleShape).background(bg).press(label, .9f, haptic, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Ic(icon, tint, iconSize) }
}

/** حالة فارغة: أيقونة وعنوان وشرح وزر اختياري. */
@Composable
fun EmptyState(icon: Icon, title: String, body: String, action: String? = null, modifier: Modifier = Modifier, onAction: (() -> Unit)? = null) {
    val c = LocalColors.current
    Column(modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Ic(icon, c.text2, 56.dp, stroke = 1.6f)
        Spacer(Modifier.height(16.dp))
        Txt(title, T.title2, align = TextAlign.Center, maxLines = 2)
        Spacer(Modifier.height(8.dp))
        Txt(body, T.body, c.text2, align = TextAlign.Center, maxLines = 5)
        if (action != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Box(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(c.accent)
                    .press(action, onClick = onAction).padding(horizontal = 22.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) { Txt(action, T.headline, Color.White) }
        }
    }
}

/** عنصر نائب أثناء التحميل (Skeleton) يظهر بعد 200ms. */
@Composable
fun Skeleton(modifier: Modifier, shape: Shape = RoundedCornerShape(10.dp)) {
    val c = LocalColors.current
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(200); show = true }
    Box(modifier.clip(shape).background(if (show) c.fill3 else Color.Transparent))
}
