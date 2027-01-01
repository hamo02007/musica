package com.musiqa.app.ui.nowplaying

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.musiqa.app.data.Art
import com.musiqa.app.data.ArtColors
import com.musiqa.app.data.Store
import com.musiqa.app.data.Track
import com.musiqa.app.data.fmtTime
import com.musiqa.app.player.Player
import com.musiqa.app.ui.Item
import com.musiqa.app.ui.LocalLook
import com.musiqa.app.ui.NpMode
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.ArtImage
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.MarqueeTxt
import com.musiqa.app.ui.components.MoreBtn
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.Haptics
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.LocalFx
import com.musiqa.app.ui.theme.Motion
import com.musiqa.app.ui.theme.NP
import com.musiqa.app.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** قص حاوية شاشة التشغيل: من مستطيل المشغل المصغّر إلى الشاشة كاملة. */
private class NpClip(val p: Float, val from: Rect, val fromR: Float, val toR: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val full = Rect(0f, 0f, size.width, size.height)
        val src = if (from == Rect.Zero) Rect(0f, size.height * .85f, size.width, size.height) else from
        val r = lerp(src, full, p)
        val rad = lerp(fromR, toR, p)
        return Outline.Rounded(RoundRect(r, CornerRadius(rad, rad)))
    }
}

@Composable
private fun rememberArtColorsNp(t: Track?): ArtColors {
    val ctx = LocalContext.current
    val ref = t?.art
    var col by remember(ref?.key) { mutableStateOf(ref?.let { Art.colorsCached(it) } ?: Art.genColors(ref?.seed ?: 3)) }
    LaunchedEffect(ref?.key) { if (ref != null) col = Art.colors(ctx, ref) }
    return col
}

@Composable
fun NowPlayingLayer() {
    val ctx = LocalContext.current
    val ps by Player.state.collectAsState()
    @Suppress("UNUSED_VARIABLE") val qs by Player.queue.collectAsState()
    val fx = LocalFx.current
    val d = LocalDims.current
    val look = LocalLook.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val p = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    // سحب الغلاف أفقيًا بين العناصر (RTL: السحب يمين = التالي)
    val swipe = remember { Animatable(0f) }
    var frozen by remember { mutableStateOf<Pair<Track?, Track?>?>(null) }
    LaunchedEffect(Ui.npOpen) {
        if (Ui.npOpen) p.animateTo(1f, if (fx.reduceMotion) tween(190) else Motion.npOpen())
        else {
            launch { dragY.animateTo(0f, Motion.npClose()) }
            p.animateTo(0f, if (fx.reduceMotion) tween(180) else Motion.npClose())
            Ui.npMode = NpMode.Cover
        }
    }
    LaunchedEffect(Unit) { snapshotFlow { p.value }.collect { Ui.npP = it } }
    val visible by remember { derivedStateOf { p.value > 0f } }
    // القيمة الحالية مباشرة من المشغل عشان بعد السحب ما يظهرش العنصر القديم ولو لإطار واحد
    val t = Player.state.value.current ?: ps.current
    if (!visible || t == null) return

    val colors = rememberArtColorsNp(t)
    val openPx = with(density) { 120.dp.toPx() }
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var target by remember { mutableStateOf(Rect.Zero) }
    val shown by animateValueAsState(target, Rect.VectorConverter, if (fx.reduceMotion) tween(180) else Motion.soft(), label = "artRect")
    val pauseK by animateFloatAsState(if (ps.playing || Ui.npMode != NpMode.Cover) 1f else .78f, if (fx.reduceMotion) tween(180) else Motion.bouncy(), label = "pause")

    val prevT = frozen?.first ?: Player.peekPrev()
    val nextT = frozen?.second ?: Player.peekNext()
    val gapPx = with(density) { 28.dp.toPx() }
    val span = (shown.width + gapPx).coerceAtLeast(1f)
    val swipeDrag = if (!look.swipeTracks) Modifier else Modifier.pointerInput(span) {
        val vt = VelocityTracker()
        detectHorizontalDragGestures(
            onDragStart = {
                vt.resetTracking()
                frozen = Player.peekPrev() to Player.peekNext()
            },
            onDragCancel = { scope.launch { swipe.animateTo(0f, Motion.bouncy()); frozen = null } },
            onDragEnd = {
                val f = frozen
                val v = vt.calculateVelocity().x
                val o = swipe.value
                val fast = 700f * density.density
                val toNext = f?.second != null && o > 0f && (o > span * .3f || v > fast)
                val toPrev = f?.first != null && o < 0f && (-o > span * .3f || -v > fast)
                scope.launch {
                    when {
                        toNext -> {
                            swipe.animateTo(span, tween(if (fx.reduceMotion) 120 else 260, easing = FastOutSlowInEasing))
                            Haptics.fire(ctx, Hap.Light)
                            Player.next()
                            frozen = null
                            swipe.snapTo(0f)
                        }
                        toPrev -> {
                            swipe.animateTo(-span, tween(if (fx.reduceMotion) 120 else 260, easing = FastOutSlowInEasing))
                            Haptics.fire(ctx, Hap.Light)
                            Player.previousTrack()
                            frozen = null
                            swipe.snapTo(0f)
                        }
                        else -> {
                            swipe.animateTo(0f, Motion.bouncy())
                            frozen = null
                        }
                    }
                }
            },
        ) { ch, dx ->
            ch.consume()
            vt.addPosition(ch.uptimeMillis, ch.position)
            val f = frozen
            val o = swipe.value + dx
            val has = if (o > 0f) f?.second != null else if (o < 0f) f?.first != null else true
            val next = if (has) o.coerceIn(-span, span) else (swipe.value + dx * .25f).coerceIn(-span * .12f, span * .12f)
            scope.launch { swipe.snapTo(next) }
        }
    }

    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned { rootCoords = it }
            .graphicsLayer {
                translationY = dragY.value
                shape = NpClip(if (fx.reduceMotion) 1f else p.value, Ui.miniBar, 27.dp.toPx(), 0f)
                clip = true
                alpha = if (fx.reduceMotion) p.value else 1f
            }
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        MeshBackground(colors, animate = Ui.npOpen)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = ((p.value - .35f) / .5f).coerceIn(0f, 1f) }
                    .padding(top = d.safeTop, bottom = d.safeBottom),
            ) {
                val onTarget: (LayoutCoordinates) -> Unit = { lc ->
                    rootCoords?.let { rc -> if (rc.isAttached && lc.isAttached) target = rc.localBoundingBoxOf(lc) }
                }
                val closeDrag = Modifier.pointerInput(Unit) {
                    val vt = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = { vt.resetTracking() },
                        onDragEnd = {
                            val v = vt.calculateVelocity().y
                            if (dragY.value > openPx || v > 800f * density.density) {
                                Haptics.fire(ctx, Hap.Light)
                                Ui.npOpen = false
                            } else scope.launch { dragY.animateTo(0f, Motion.bouncy()) }
                        },
                        onDragCancel = { scope.launch { dragY.animateTo(0f, Motion.bouncy()) } },
                    ) { ch, dy ->
                        ch.consume()
                        vt.addPosition(ch.uptimeMillis, ch.position)
                        scope.launch { dragY.snapTo((dragY.value + dy).coerceAtLeast(0f)) }
                    }
                }.then(swipeDrag)
                if (d.tablet && d.landscape || d.width >= 700.dp) TabletLayout(t, colors, closeDrag, onTarget) { swipe.value / span }
                else PhoneLayout(t, colors, closeDrag, onTarget) { swipe.value / span }
            }
        }
        // الغلاف المشترك: يتحول من صورة المشغل المصغّر إلى موضعه في الشاشة، ويتحرك مع السحب الأفقي
        if (shown != Rect.Zero) {
            val mini = Ui.miniArt
            with(density) {
                // العنصر المجاور: التالي يدخل من الشمال، والسابق من اليمين
                if (look.swipeTracks) {
                    listOf(nextT to -1f, prevT to 1f).forEach { (nt, side) ->
                        if (nt != null) key(nt.key, side) {
                            Box(
                                Modifier
                                    .offset { IntOffset(shown.left.roundToInt(), shown.top.roundToInt()) }
                                    .size(shown.width.toDp(), shown.height.toDp())
                                    .graphicsLayer {
                                        val o = swipe.value
                                        val showIt = (side < 0f && o > 0f) || (side > 0f && o < 0f)
                                        alpha = if (showIt) p.value else 0f
                                        translationX = o + side * span
                                        val k = .92f + .08f * (abs(o) / span).coerceIn(0f, 1f)
                                        scaleX = k; scaleY = k
                                        val rad = if (shown.width < 80.dp.toPx()) 6.dp.toPx() else 12.dp.toPx()
                                        shape = RoundedCornerShape(rad)
                                        clip = true
                                    },
                            ) {
                                ArtImage(nt.art, Modifier.fillMaxSize(), RoundedCornerShape(0.dp), 480.dp, if (nt.isLive) Icon.Radio else Icon.Note)
                            }
                        }
                    }
                }
                key(t.key, t.uid) {
                    Box(
                        Modifier
                            .offset { IntOffset(shown.left.roundToInt(), shown.top.roundToInt()) }
                            .size(shown.width.toDp(), shown.height.toDp())
                            .graphicsLayer {
                                val pp = if (fx.reduceMotion || mini == Rect.Zero) 1f else p.value
                                val sMini = if (shown.width > 0f) mini.width / shown.width else 1f
                                val sw = swipe.value
                                val k = lerp(sMini, 1f, pp) * pauseK * (1f - .08f * (abs(sw) / span).coerceIn(0f, 1f))
                                scaleX = k; scaleY = k
                                translationX = lerp(mini.center.x - shown.center.x, 0f, pp) + sw
                                translationY = lerp(mini.center.y - shown.center.y - dragY.value, 0f, pp)
                                transformOrigin = TransformOrigin.Center
                                shadowElevation = (if (ps.playing) 28.dp.toPx() else 10.dp.toPx()) * pp
                                val rad = if (shown.width < 80.dp.toPx()) 6.dp.toPx() else 12.dp.toPx()
                                shape = RoundedCornerShape(lerp(8.dp.toPx() / k.coerceAtLeast(.05f), rad, pp))
                                clip = true
                            }
                            .then(if (Ui.npMode != NpMode.Cover && !d.tablet) Modifier.press("الغلاف", .96f) { Ui.npMode = NpMode.Cover } else Modifier),
                    ) {
                        ArtImage(t.art, Modifier.fillMaxSize(), RoundedCornerShape(0.dp), 720.dp, if (t.isLive) Icon.Radio else Icon.Note)
                    }
                }
            }
        }
    }
}

@Composable
private fun Grabber(modifier: Modifier) {
    Box(
        modifier.fillMaxWidth().height(24.dp)
            .semantics { contentDescription = "إغلاق" }
            .press("إغلاق", 1f) { Ui.npOpen = false },
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(36.dp, 5.dp).clip(RoundedCornerShape(2.5.dp)).background(Color.White.copy(alpha = .36f))) }
}

@Composable
private fun PhoneLayout(t: Track, colors: ArtColors, closeDrag: Modifier, onTarget: (LayoutCoordinates) -> Unit, swipeFrac: () -> Float) {
    val d = LocalDims.current
    val mode = Ui.npMode
    val lyr = rememberLyrics(t)
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Grabber(closeDrag)
        if (mode == NpMode.Cover) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).then(closeDrag), contentAlignment = Alignment.Center) {
                val s = minOf(maxWidth, maxHeight - 16.dp, 342.dp * (d.width / 390.dp).coerceIn(.8f, 1.15f))
                Box(Modifier.size(s).onGloballyPositioned(onTarget))
            }
            MetaRow(t, swipeFrac)
        } else {
            Row(Modifier.fillMaxWidth().height(64.dp).then(closeDrag), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).onGloballyPositioned(onTarget))
                Spacer(Modifier.width(12.dp))
                MetaText(t, Modifier.weight(1f), small = true)
                MetaButtons(t)
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (mode == NpMode.Lyrics) LyricsPanel(t, lyr, Modifier.fillMaxSize())
                else QueuePanel(colors.ink, Modifier.fillMaxSize())
            }
        }
        Controls(t, colors)
    }
}

@Composable
private fun TabletLayout(t: Track, colors: ArtColors, closeDrag: Modifier, onTarget: (LayoutCoordinates) -> Unit, swipeFrac: () -> Float) {
    val lyr = rememberLyrics(t)
    Column(Modifier.fillMaxSize()) {
        Grabber(closeDrag)
        Row(Modifier.fillMaxSize().padding(horizontal = 32.dp)) {
            Column(Modifier.weight(.46f).fillMaxHeight().then(closeDrag)) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    val s = minOf(maxWidth - 16.dp, maxHeight - 16.dp, 460.dp)
                    Box(Modifier.size(s).onGloballyPositioned(onTarget))
                }
                MetaRow(t, swipeFrac)
                Controls(t, colors)
            }
            Spacer(Modifier.width(32.dp))
            Box(Modifier.weight(.54f).fillMaxHeight().padding(bottom = 16.dp)) {
                if (Ui.npMode == NpMode.Queue) QueuePanel(colors.ink, Modifier.fillMaxSize())
                else LyricsPanel(t, lyr, Modifier.fillMaxSize(), big = true)
            }
        }
    }
}

@Composable
private fun MetaText(t: Track, modifier: Modifier, small: Boolean = false) {
    Column(modifier) {
        MarqueeTxt(t.title, if (small) T.headline else T.title2, NP.text)
        MarqueeTxt(
            t.artist.ifBlank { "راديو" }, if (small) T.footnote else T.title3, NP.text2,
            Modifier.then(if (t.song != null) Modifier.press(t.artist, .98f) { Ui.npOpen = false; Ui.push(com.musiqa.app.ui.Route.ArtistR(t.artist)) } else Modifier),
        )
    }
}

@Composable
private fun MetaButtons(t: Track) {
    val favs by Store.favs.collectAsState()
    val key = t.song?.let { "s:${it.id}" } ?: t.station?.let { "st:${it.uuid}" }
    val fav = key != null && key in favs
    if (key != null) {
        Box(
            Modifier.size(44.dp).press(if (fav) "إزالة من المفضلة" else "إضافة إلى المفضلة", .88f, Hap.Soft) {
                val now = Store.toggleFav(key)
                Ui.toast(if (now) Icon.StarF else Icon.Star, if (now) "أُضيفت إلى المفضلة" else "أُزيلت من المفضلة")
            },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(NP.btn), contentAlignment = Alignment.Center) { Ic(if (fav) Icon.StarF else Icon.Star, NP.text, 18.dp) }
        }
    }
    val item: Item? = t.song?.let { Item.S(it) } ?: t.station?.let { Item.St(it) }
    if (item != null) MoreBtn(item, NP.text, bg = NP.btn)
}

/** العنوان يخفت ويتحرك قليلًا مع سحب الغلاف (القراءة في مرحلة الرسم فقط). */
@Composable
private fun MetaRow(t: Track, swipeFrac: () -> Float) {
    Row(
        Modifier.fillMaxWidth().height(54.dp).padding(top = 4.dp).graphicsLayer {
            val f = swipeFrac()
            alpha = 1f - (abs(f) * 1.6f).coerceIn(0f, 1f)
            translationX = f * 60.dp.toPx()
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MetaText(t, Modifier.weight(1f))
        MetaButtons(t)
    }
}

// ---------------- التحكم ----------------
@Composable
private fun Controls(t: Track, colors: ArtColors) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Scrubber(t)
            Transport()
            VolumeBar()
        }
        Toolbar(colors.ink)
    }
}

/** شريط التقدم: بلا مقبض، يتمدد 7 → 13 عند السحب، ويبقى LTR. */
@Composable
private fun Scrubber(t: Track) {
    val ctx = LocalContext.current
    val ps by Player.state.collectAsState()
    val pos by rememberPosition(250L)
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    val thick by animateFloatAsState(if (dragFrac != null) 13f else 7f, Motion.bouncy(), label = "thick")
    val dur = ps.durationMs.coerceAtLeast(1L)
    val frac = dragFrac ?: (pos.toFloat() / dur).coerceIn(0f, 1f)
    val shown = if (dragFrac != null) (dragFrac!! * dur).toLong() else pos
    val lossless = t.song?.mime?.let { it.contains("flac") || it.contains("wav") || it.contains("alac") } == true
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        if (t.isLive) {
            Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(3.5.dp)).background(NP.track))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Row(Modifier.clip(RoundedCornerShape(10.dp)).background(NP.btn).padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFA2D48)))
                    Spacer(Modifier.width(6.dp))
                    Txt("مباشر", T.caption2, NP.text)
                }
            }
            return
        }
        Box(
            Modifier.fillMaxWidth().height(44.dp)
                .semantics {
                    contentDescription = "موضع التشغيل"
                    progressBarRangeInfo = ProgressBarRangeInfo(frac, 0f..1f)
                    setProgress { v -> Player.seekTo((v * dur).toLong()); true }
                }
                .pointerInput(dur) {
                    detectTapGestures { o -> Player.seekTo(((o.x / size.width).coerceIn(0f, 1f) * dur).toLong()) }
                }
                .pointerInput(dur) {
                    detectDragGestures(
                        onDragStart = { o -> dragFrac = (o.x / size.width).coerceIn(0f, 1f); Haptics.fire(ctx, Hap.Medium) },
                        onDragEnd = { dragFrac?.let { Player.seekTo((it * dur).toLong()) }; dragFrac = null },
                        onDragCancel = { dragFrac = null },
                    ) { ch, _ -> ch.consume(); dragFrac = (ch.position.x / size.width).coerceIn(0f, 1f) }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxWidth().height(13.dp)) {
                val h = thick.dp.toPx()
                val top = (size.height - h) / 2
                drawRoundRect(NP.track, Offset(0f, top), Size(size.width, h), CornerRadius(h / 2))
                drawRoundRect(if (dragFrac != null) Color.White else NP.fill, Offset(0f, top), Size(size.width * frac, h), CornerRadius(h / 2))
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Txt(fmtTime(shown), T.num, NP.text2)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (lossless) Box(Modifier.border(.75.dp, NP.text2, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp)) { Txt("Lossless", T.caption2.copy(fontFamily = T.num.fontFamily), NP.text2) }
            }
            Txt("-" + fmtTime(dur - shown), T.num, NP.text2)
        }
    }
}

/** أزرار النقل 34/48/34 بأهداف لمس 64/76 وهالة ضغط. لا عشوائي ولا تكرار هنا. */
@Composable
private fun Transport() {
    val ps by Player.state.collectAsState()
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        HaloBtn(Icon.Prev, "السابق", 34.dp, 64.dp) { Haptics.fire(ctx, Hap.Light); Player.previous() }
        HaloBtn(if (ps.playing) Icon.Pause else Icon.Play, if (ps.playing) "إيقاف مؤقت" else "تشغيل", 48.dp, 76.dp) { Haptics.fire(ctx, Hap.Soft); Player.toggle() }
        HaloBtn(Icon.Next, "التالي", 34.dp, 64.dp) { Haptics.fire(ctx, Hap.Light); Player.next() }
    }
}

@Composable
private fun HaloBtn(icon: Icon, label: String, iconSize: Dp, target: Dp, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val halo by animateFloatAsState(if (pressed) 1f else 0f, tween(160), label = "halo")
    val s by animateFloatAsState(if (pressed) .86f else 1f, Motion.bouncy(), label = "hs")
    Box(
        Modifier.size(target)
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false }, onTap = { onClick() })
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(target).graphicsLayer { alpha = halo; scaleX = .8f + .2f * halo; scaleY = .8f + .2f * halo }.clip(CircleShape).background(NP.btn))
        Ic(icon, NP.text, iconSize, modifier = Modifier.graphicsLayer { scaleX = s; scaleY = s })
    }
}

/** شريط الصوت: يتحكم بصوت الوسائط في النظام. */
@Composable
private fun VolumeBar() {
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = remember { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var v by remember { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max) }
    var dragging by remember { mutableStateOf(false) }
    val thick by animateFloatAsState(if (dragging) 13f else 7f, Motion.bouncy(), label = "vthick")
    LaunchedEffect(Unit) {
        while (true) {
            if (!dragging) v = am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
            delay(800)
        }
    }
    fun set(f: Float) {
        val nv = f.coerceIn(0f, 1f)
        val prevStep = (v * max).roundToInt()
        v = nv
        val step = (nv * max).roundToInt()
        if (step != prevStep) {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
            if (step == 0 || step == max) Haptics.fire(ctx, Hap.Medium)
        }
    }
    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(Icon.VolMin, NP.text2, 18.dp)
        Box(
            Modifier.weight(1f).height(44.dp).padding(horizontal = 10.dp)
                .semantics {
                    contentDescription = "مستوى الصوت"
                    progressBarRangeInfo = ProgressBarRangeInfo(v, 0f..1f)
                    setProgress { x -> set(x); true }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { o -> dragging = true; set(o.x / size.width) },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { ch, _ -> ch.consume(); set(ch.position.x / size.width) }
                }
                .pointerInput(Unit) { detectTapGestures { o -> set(o.x / size.width) } },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxWidth().height(13.dp)) {
                val h = thick.dp.toPx()
                val top = (size.height - h) / 2
                drawRoundRect(NP.track, Offset(0f, top), Size(size.width, h), CornerRadius(h / 2))
                drawRoundRect(if (dragging) Color.White else NP.fill, Offset(0f, top), Size(size.width * v, h), CornerRadius(h / 2))
            }
        }
        Ic(Icon.VolMax, NP.text2, 18.dp)
    }
}

/** شريط الأدوات: الكلمات · الإخراج · قائمة الانتظار، والحالة النشطة حبة بيضاء 36. */
@Composable
private fun Toolbar(ink: Color) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        ToolBtn(Icon.Lyrics, "الكلمات", Ui.npMode == NpMode.Lyrics, ink) { Ui.npMode = if (Ui.npMode == NpMode.Lyrics) NpMode.Cover else NpMode.Lyrics }
        ToolBtn(Icon.Output, "الإخراج", false, ink) { openOutput(ctx) }
        ToolBtn(Icon.Queue, "قائمة الانتظار", Ui.npMode == NpMode.Queue, ink) { Ui.npMode = if (Ui.npMode == NpMode.Queue) NpMode.Cover else NpMode.Queue }
    }
}

@Composable
private fun ToolBtn(icon: Icon, label: String, on: Boolean, ink: Color, onClick: () -> Unit) {
    Box(Modifier.size(56.dp, 48.dp).press(label, .9f, Hap.Light, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(if (on) NP.pill else Color.Transparent), contentAlignment = Alignment.Center) {
            Ic(icon, if (on) ink else NP.text2, 22.dp)
        }
    }
}

private fun openOutput(ctx: Context) {
    val intents = buildList {
        if (Build.VERSION.SDK_INT >= 29) add(Intent(Settings.Panel.ACTION_VOLUME))
        add(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        add(Intent(Settings.ACTION_SOUND_SETTINGS))
    }
    for (i in intents) {
        if (runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
}
