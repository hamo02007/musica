package com.musiqa.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.musiqa.app.data.PerfMode
import com.musiqa.app.data.Store
import com.musiqa.app.player.Player
import com.musiqa.app.ui.components.ArtImage
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.MarqueeTxt
import com.musiqa.app.ui.components.TrackSwiper
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.glass
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.Haptics
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.LocalFx
import com.musiqa.app.ui.theme.Motion
import com.musiqa.app.ui.theme.T
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * الكروم العائم: شريط تبويب (3–5 تبويبات حسب الإعدادات) + زر بحث 62، والمشغل المصغّر فوقهما.
 * مؤشر التبويب يتبع سحب الصفحات لحظة بلحظة، والمشغل المصغّر يتسحب يمين/شمال بين العناصر.
 * الإحداثيات مطلقة (يسار→يمين) مع ترتيب RTL يدوي.
 */
@Composable
fun Chrome() {
    val ctx = LocalContext.current
    val c = LocalColors.current
    val d = LocalDims.current
    val fx = LocalFx.current
    val look = LocalLook.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val ps by Player.state.collectAsState()
    val hasMini = ps.current != null
    val tabs = look.tabs
    val tabsNow = rememberUpdatedState(tabs)
    val n = tabs.size

    val minP by animateFloatAsState(if (Ui.chromeMin && !Ui.searchActive) 1f else 0f, if (fx.reduceMotion) tween(180) else Motion.chrome(), label = "min")
    val srchP by animateFloatAsState(if (Ui.searchActive) 1f else 0f, if (fx.reduceMotion) tween(180) else Motion.chrome(), label = "srch")
    val tabIdx = tabs.indexOf(Ui.tab)
    val selPos by animateFloatAsState(tabIdx.coerceAtLeast(0).toFloat(), if (fx.reduceMotion) tween(150) else Motion.soft(), label = "sel")

    var lensOn by remember { mutableStateOf(false) }
    val lensX = remember { Animatable(0f) }
    val lensA by animateFloatAsState(if (lensOn) 1f else 0f, tween(if (lensOn) 140 else 220), label = "lensA")
    var overshoot by remember { mutableFloatStateOf(0f) }
    val highLive = fx.perf == PerfMode.High

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val W = maxWidth
            val H = maxHeight
            val orb = 62.dp
            val gap = 10.dp
            val capW: Dp = if (d.tablet) 440.dp else (W - 32.dp - orb - gap).coerceIn(286.dp, 340.dp)
            val groupW = capW + gap + orb
            val groupL = (W - groupW) / 2
            val capL = groupL + orb + gap
            val orbL = groupL
            val y0 = H - d.safeBottom - 10.dp
            val barTop = y0 - 62.dp
            val tabW = (capW - 8.dp) / n
            val mini0L = if (d.tablet) groupL else 16.dp
            val mini0R = if (d.tablet) groupL + groupW else W - 16.dp

            // ---------- الجسر السائل ----------
            val mergeK = ((overshoot / with(density) { 44.dp.toPx() }).coerceIn(0f, 1f) * lensA)
                .coerceAtLeast(if (fx.reduceMotion) 0f else sin(PI.toFloat() * srchP) * .9f * (1f - minP))
            if (mergeK > .02f && minP < .5f) {
                Canvas(Modifier.fillMaxSize()) {
                    val ex = capL.toPx()
                    val ox = (orbL + orb).toPx()
                    val cy = (barTop + 31.dp).toPx()
                    val hh = 31.dp.toPx() * (.82f + .1f * mergeK)
                    val neck = lerp(3f, 22f, mergeK).dp.toPx()
                    val mx = (ex + ox) / 2
                    val path = Path().apply {
                        moveTo(ex + 14.dp.toPx(), cy - hh)
                        cubicTo(mx, cy - hh, mx, cy - neck, mx, cy - neck)
                        cubicTo(mx, cy - neck, mx, cy - hh, ox - 14.dp.toPx(), cy - hh)
                        lineTo(ox - 14.dp.toPx(), cy + hh)
                        cubicTo(mx, cy + hh, mx, cy + neck, mx, cy + neck)
                        cubicTo(mx, cy + neck, mx, cy + hh, ex + 14.dp.toPx(), cy + hh)
                        close()
                    }
                    drawPath(path, if (fx.reduceTransparency || fx.perf == PerfMode.Lite) c.bg2 else c.tabFill.copy(alpha = (c.tabFill.alpha + .2f).coerceAtMost(.95f)), alpha = mergeK.coerceIn(0f, 1f))
                }
            }

            // ---------- المشغل المصغّر ----------
            if (hasMini) {
                val t = ps.current!!
                val h = lerp(54f, 48f, minP).dp
                val top = lerp((barTop - 8.dp - 54.dp).value, (y0 - 48.dp).value, minP).dp
                val left = lerp(mini0L.value, 16f, minP).dp
                val right = lerp(mini0R.value, (W - 74.dp).value, minP).dp
                Box(
                    Modifier
                        .absoluteOffset(left, top)
                        .size(right - left, h)
                        .graphicsLayer { alpha = 1f - srchP; scaleX = lerp(1f, .7f, srchP); scaleY = lerp(1f, .7f, srchP) }
                        .onGloballyPositioned { Ui.miniBar = it.boundsInRoot() }
                        .glass(RoundedCornerShape(h / 2), c.miniFill, live = true)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { ch, dy -> if (dy < -6f) { ch.consume(); Ui.npOpen = true } }
                        }
                        .press("قيد التشغيل: ${t.title}", .98f) { Ui.npOpen = true },
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            val artS = lerp(38f, 34f, minP).dp
                            // الجزء ده بيتسحب فعليًا: الغلاف والعنوان بيتحركوا مع الإصبع والعنصر المجاور بيدخل
                            TrackSwiper(Modifier.weight(1f).fillMaxHeight()) { tr, isCur ->
                                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(Modifier.width(lerp(14f, 10f, minP).dp))
                                    Box(Modifier.size(artS).then(if (isCur) Modifier.onGloballyPositioned { Ui.miniArt = it.boundsInRoot() } else Modifier)) {
                                        ArtImage(tr.art, Modifier.fillMaxSize(), RoundedCornerShape(lerp(8f, 7f, minP).dp), 96.dp, if (tr.isLive) Icon.Radio else Icon.Note)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        MarqueeTxt(tr.title, T.sub.copy(fontWeight = FontWeight.SemiBold), c.text)
                                        if (minP < .5f) Txt(tr.artist, T.footnote, c.text2)
                                    }
                                }
                            }
                            Box(Modifier.size(44.dp).press(if (ps.playing) "إيقاف مؤقت" else "تشغيل", .86f, Hap.Soft) { Player.toggle() }, contentAlignment = Alignment.Center) {
                                Ic(if (ps.playing) Icon.Pause else Icon.Play, c.text, 22.dp)
                            }
                            Box(Modifier.size(44.dp).press("التالي", .86f, Hap.Light) { Player.next() }, contentAlignment = Alignment.Center) {
                                Ic(Icon.Next, c.text, 24.dp)
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                    }
                }
            }

            // ---------- شريط التبويب ----------
            val capA = (1f - minP) * (1f - srchP)
            if (capA > .01f) {
                Box(
                    Modifier
                        .absoluteOffset(capL, barTop)
                        .size(capW, 62.dp)
                        .graphicsLayer {
                            alpha = capA
                            val k = lerp(1f, .3f, maxOf(minP, srchP * .8f)) * (1f + .02f * lensA)
                            scaleX = k; scaleY = k
                            transformOrigin = TransformOrigin(1f, .5f)
                        }
                        .glass(RoundedCornerShape(31.dp), c.tabFill, live = true)
                        .pointerInput(n) {
                            val tabPx = tabW.toPx()
                            fun idxAt(x: Float): Int = ((n - 1) - ((x - 4.dp.toPx()) / tabPx).toInt()).coerceIn(0, n - 1)
                            fun tabAt(x: Float): Tab? = tabsNow.value.getOrNull(idxAt(x))
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                var dragged = false
                                var lastIdx = idxAt(down.position.x)
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!dragged && abs(ch.position.x - down.position.x) > 8.dp.toPx()) {
                                        dragged = true
                                        lensOn = true
                                        scope.launch { lensX.snapTo(ch.position.x) }
                                        Haptics.fire(ctx, Hap.Medium)
                                    }
                                    if (dragged) {
                                        ch.consume()
                                        val x = ch.position.x
                                        scope.launch { lensX.animateTo(x.coerceIn(tabPx / 2, size.width - tabPx / 2), Motion.soft()) }
                                        overshoot = (-x).coerceAtLeast(0f)
                                        val i = idxAt(x)
                                        if (i != lastIdx) { lastIdx = i; Haptics.fire(ctx, Hap.Select) }
                                    }
                                    if (!ch.pressed) {
                                        if (dragged) {
                                            lensOn = false
                                            if (overshoot > 44.dp.toPx()) Ui.enterSearch(ctx)
                                            else tabAt(ch.position.x)?.let { Ui.selectTab(it, ctx) }
                                            overshoot = 0f
                                        } else {
                                            tabAt(ch.position.x)?.let { Ui.selectTab(it, ctx) }
                                        }
                                        break
                                    }
                                }
                            }
                        },
                ) {
                    if (tabIdx >= 0) {
                        Box(
                            Modifier.absoluteOffset {
                                // أثناء سحب الصفحات المؤشر يمشي مع الإصبع بالظبط
                                val p = if (Ui.pagerMoving && Ui.tab != Tab.Search) Ui.pagerPos.coerceIn(0f, (n - 1).toFloat()) else selPos
                                IntOffset((4.dp.toPx() + ((n - 1) - p) * tabW.toPx()).roundToInt(), 4.dp.roundToPx())
                            }
                                .size(tabW, 54.dp)
                                .graphicsLayer { alpha = 1f - lensA * .6f }
                                .clip(RoundedCornerShape(27.dp)).background(c.pillSel),
                        )
                    }
                    if (lensA > .01f) {
                        Box(
                            Modifier.absoluteOffset { IntOffset((lensX.value - tabW.toPx() * .58f).roundToInt(), (-3).dp.roundToPx()) }
                                .size(tabW * 1.16f, 68.dp)
                                .graphicsLayer { alpha = lensA; scaleX = .9f + .1f * lensA; scaleY = .9f + .1f * lensA }
                                .glass(RoundedCornerShape(34.dp), if (c.dark) Color.White.copy(alpha = .16f) else Color.White.copy(alpha = .55f), live = false, elevation = 10.dp),
                        )
                    }
                    tabs.forEachIndexed { i, tab ->
                        val x = 4.dp + tabW * ((n - 1) - i)
                        val on = i == tabIdx
                        Column(
                            Modifier.absoluteOffset(x, 4.dp).size(tabW, 54.dp)
                                .semantics {
                                    role = Role.Tab; selected = on; contentDescription = tab.title
                                    onClick(tab.title) { Ui.selectTab(tab, ctx); true }
                                }
                                .graphicsLayer {
                                    val centerX = (x + tabW / 2).toPx()
                                    val prox = if (lensA > 0f) (1f - abs(lensX.value - centerX) / (tabW.toPx() * .9f)).coerceIn(0f, 1f) else 0f
                                    val k = 1f + .22f * prox * lensA
                                    scaleX = k; scaleY = k
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            val tint = if (on) c.accent else c.text
                            Ic(if (on) tab.iconF else tab.icon, tint, if (look.labels) 24.dp else 27.dp, stroke = if (on) 2.3f else 1.9f)
                            if (look.labels) Txt(tab.title, if (on) T.tab.copy(fontWeight = FontWeight.SemiBold) else T.tab, tint, align = TextAlign.Center)
                        }
                    }
                }
            }

            // ---------- زر البحث ----------
            val orbA = (1f - minP) * (1f - srchP)
            if (orbA > .01f) {
                val pull = (mergeK * 6f).dp
                Box(
                    Modifier
                        .absoluteOffset(orbL + pull, barTop)
                        .size(orb)
                        .graphicsLayer {
                            alpha = orbA
                            val k = lerp(1f, .4f, minP) * (1f + .06f * mergeK)
                            scaleX = k * (1f + .08f * mergeK); scaleY = k
                        }
                        .glass(CircleShape, c.tabFill, live = highLive)
                        .semantics { role = Role.Tab; selected = Ui.tab == Tab.Search }
                        .press("بحث", .9f) { Ui.enterSearch(ctx) },
                    contentAlignment = Alignment.Center,
                ) { Ic(Icon.Search, if (Ui.tab == Tab.Search) c.accent else c.text, 24.dp, stroke = 2.1f) }
            }

            // ---------- دائرة التبويب ----------
            val circA = maxOf(minP, srchP)
            if (circA > .01f) {
                Box(
                    Modifier
                        .absoluteOffset(W - 16.dp - 48.dp, y0 - 48.dp)
                        .size(48.dp)
                        .graphicsLayer { alpha = circA; val k = lerp(.6f, 1f, circA); scaleX = k; scaleY = k }
                        .glass(CircleShape, c.tabFill, live = highLive)
                        .press(if (Ui.searchActive) "إغلاق البحث والعودة للتبويبات" else "توسيع شريط التبويب", .9f, Hap.Light) {
                            if (Ui.searchActive) Ui.exitSearch()
                            Ui.chromeMin = false
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val cur = if (Ui.searchActive) null else Ui.tab.takeIf { it != Tab.Search }
                    Ic(cur?.iconF ?: Icon.Search, c.accent, 22.dp)
                }
            }

            // ---------- حقل البحث وزر الإغلاق ----------
            if (srchP > .01f) {
                val focus = remember { FocusRequester() }
                val kb = LocalSoftwareKeyboardController.current
                LaunchedEffect(Ui.searchActive) { if (Ui.searchActive) { kotlinx.coroutines.delay(120); runCatching { focus.requestFocus() } } }
                Box(
                    Modifier
                        .absoluteOffset(74.dp, y0 - 48.dp)
                        .size(W - 148.dp, 48.dp)
                        .graphicsLayer {
                            alpha = srchP
                            scaleX = lerp(.6f, 1f, srchP); scaleY = lerp(.6f, 1f, srchP)
                            transformOrigin = TransformOrigin(0f, .5f)
                        }
                        .glass(RoundedCornerShape(24.dp), c.tabFill, live = true),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Ic(Icon.Search, c.text2, 18.dp)
                            Spacer(Modifier.width(6.dp))
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (Ui.query.isEmpty()) Txt("الفنانون والأغاني والكلمات", T.body, c.text3)
                                BasicTextField(
                                    value = Ui.query,
                                    onValueChange = { Ui.query = it.take(80) },
                                    singleLine = true,
                                    textStyle = T.body.copy(color = c.text),
                                    cursorBrush = SolidColor(c.accent),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { Store.addSearch(Ui.query); kb?.hide() }),
                                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                                )
                            }
                            if (Ui.query.isNotEmpty()) {
                                Box(Modifier.size(32.dp).press("مسح النص", .9f) { Ui.query = "" }, contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(18.dp).clip(CircleShape).background(c.text3), contentAlignment = Alignment.Center) { Ic(Icon.X, c.bg, 12.dp, stroke = 2.6f) }
                                }
                            }
                        }
                    }
                }
                Box(
                    Modifier
                        .absoluteOffset(16.dp, y0 - 48.dp)
                        .size(48.dp)
                        .graphicsLayer { alpha = srchP; val k = lerp(.6f, 1f, srchP); scaleX = k; scaleY = k }
                        .glass(CircleShape, c.tabFill, live = highLive)
                        .press("إغلاق البحث", .9f, Hap.Light) { kb?.hide(); Ui.exitSearch() },
                    contentAlignment = Alignment.Center,
                ) { Ic(Icon.X, c.text, 20.dp, stroke = 2.2f) }
            }
        }
    }
}
