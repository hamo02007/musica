package com.musiqa.app.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.ArtRef
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.Store
import com.musiqa.app.data.Track
import com.musiqa.app.data.songsCount
import com.musiqa.app.player.Player
import com.musiqa.app.ui.CtxMenu
import com.musiqa.app.ui.Item
import com.musiqa.app.ui.Route
import com.musiqa.app.ui.SheetReq
import com.musiqa.app.ui.Tab
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.Haptics
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.LocalFx
import com.musiqa.app.ui.theme.Motion
import com.musiqa.app.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// =====================================================================
// هدف القائمة السياقية: ضغط مطوّل 400ms (تحضير عند 120ms)، وحركة > 10px تلغيه،
// ثم التمرير للاختيار دون رفع الإصبع.
// =====================================================================
private object MenuBridge {
    var actions: List<() -> Unit> = emptyList()
}

private const val UP = 1
private const val CANCEL = 2

private suspend fun AwaitPointerEventScope.track(id: PointerId, start: Offset, slop: Float): Int {
    while (true) {
        val ev = awaitPointerEvent()
        val ch = ev.changes.firstOrNull { it.id == id } ?: return CANCEL
        if (ch.isConsumed) return CANCEL
        if (!ch.pressed) return UP
        if ((ch.position - start).getDistance() > slop) return CANCEL
    }
}

fun openMenu(item: Item, bounds: Rect, layer: androidx.compose.ui.graphics.layer.GraphicsLayer?, circle: Boolean, viaLong: Boolean) {
    Ui.hover = -1
    Ui.menuRects.clear()
    Ui.menu = CtxMenu(item, bounds, layer, circle, Ui.tab == Tab.Library && Ui.stack.isEmpty() || (Ui.stack.lastOrNull() is Route.LibList), viaLong)
}

fun Modifier.ctxTarget(
    item: Item,
    label: String,
    circle: Boolean = false,
    row: Boolean = false,
    onClick: () -> Unit,
): Modifier = composed {
    val ctx = LocalContext.current
    val c = LocalColors.current
    val density = LocalDensity.current
    val layer = rememberGraphicsLayer()
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var pressed by remember { mutableStateOf(false) }
    val s by animateFloatAsState(if (pressed && !row) .96f else 1f, Motion.bouncy(), label = "ctxPress")
    val slop = with(density) { 10.dp.toPx() }
    fun launchMenu() {
        val cc = coords ?: return
        Haptics.fire(ctx, Hap.Medium)
        openMenu(item, cc.boundsInRoot(), layer, circle, true)
    }
    this
        .onGloballyPositioned { coords = it }
        .graphicsLayer { scaleX = s; scaleY = s }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            if (pressed && row) drawRect(c.rowHl)
        }
        .semantics {
            contentDescription = label
            this.onClick(label) { onClick(); true }
            this.onLongClick("خيارات") { launchMenu(); true }
        }
        .pointerInput(item) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val r1 = withTimeoutOrNull(120L) { track(down.id, down.position, slop) }
                if (r1 == UP) { onClick(); return@awaitEachGesture }
                if (r1 == CANCEL) return@awaitEachGesture
                pressed = true
                val r2 = withTimeoutOrNull(280L) { track(down.id, down.position, slop) }
                pressed = false
                if (r2 == UP) { onClick(); return@awaitEachGesture }
                if (r2 == CANCEL) return@awaitEachGesture
                launchMenu()
                // التمرير للاختيار
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    ch.consume()
                    val cc = coords ?: break
                    val p = cc.localToRoot(ch.position)
                    hoverAt(p, ctx)
                    if (!ch.pressed) { releaseAt(); break }
                }
            }
        }
}

private fun hoverAt(p: Offset, ctx: android.content.Context) {
    if (Ui.menu == null) return
    val idx = Ui.menuRects.entries.firstOrNull { it.value.contains(p) }?.key ?: -1
    if (idx != Ui.hover) {
        Ui.hover = idx
        if (idx >= 0) Haptics.fire(ctx, Hap.Select)
    }
}

private fun releaseAt() {
    val i = Ui.hover
    if (i >= 0) {
        val a = MenuBridge.actions.getOrNull(i)
        Ui.menu = null
        Ui.hover = -1
        a?.invoke()
    }
}

/** زر «المزيد» (…) يفتح القائمة دون معاينة. */
@Composable
fun MoreBtn(item: Item, tint: Color, modifier: Modifier = Modifier, bg: Color = Color.Transparent, size: androidx.compose.ui.unit.Dp = 44.dp) {
    var rect by remember { mutableStateOf(Rect.Zero) }
    Box(
        modifier.size(size).onGloballyPositioned { rect = it.boundsInRoot() }
            .press("المزيد", .9f, Hap.Light) { openMenu(item, rect, null, false, false) },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(if (bg == Color.Transparent) size else 32.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
            Ic(Icon.More, tint, 20.dp)
        }
    }
}

// =====================================================================
// طبقة القائمة السياقية
// =====================================================================
private class MI(val label: String, val icon: Icon, val danger: Boolean = false, val accentIcon: Boolean = false, val run: () -> Unit)

@Composable
fun ContextMenuLayer() {
    val m = Ui.menu ?: return
    val ctx = LocalContext.current
    val c = LocalColors.current
    val d = LocalDims.current
    val fx = LocalFx.current
    val density = LocalDensity.current
    val favs by Store.favs.collectAsState()
    val item = m.item
    val fav = Ui.favKey(item) in favs

    val groups: List<List<MI>> = remember(m, fav) {
        val g = ArrayList<List<MI>>()
        if (item is Item.St) {
            g += listOf(MI("تشغيل", Icon.Play) { Player.playTrack(Track.of(item.station), item.station.name) })
        } else {
            g += listOf(
                MI("تشغيل التالي", Icon.PNext) { Player.playNext(Ui.tracksOf(item)); Ui.toast(Icon.PNext, "ستُشغّل بعد الحالية") },
                MI("تشغيل أخيرًا", Icon.PLast) { Player.playLast(Ui.tracksOf(item)); Ui.toast(Icon.PLast, "أُضيفت إلى قائمة الانتظار") },
            )
        }
        val g2 = ArrayList<MI>()
        if (item !is Item.St && item !is Item.Pl) g2 += MI("إضافة إلى قائمة تشغيل…", Icon.AddPl) { Ui.sheet = SheetReq.AddTo(Ui.songsOf(item).map { it.id }) }
        if (item !is Item.Pl) g2 += MI(if (fav) "إزالة من المفضلة" else "إضافة إلى المفضلة", if (fav) Icon.StarF else Icon.Star, accentIcon = fav) {
            val now = Store.toggleFav(Ui.favKey(item))
            Haptics.fire(ctx, Hap.Soft)
            Ui.toast(if (now) Icon.StarF else Icon.Star, if (now) "أُضيفت إلى المفضلة" else "أُزيلت من المفضلة")
        }
        if (g2.isNotEmpty()) g += g2
        val g3 = ArrayList<MI>()
        if (item is Item.S) g3 += MI("الذهاب إلى الألبوم", Icon.Album) { Ui.npOpen = false; Ui.push(Route.AlbumR(item.song.albumId)) }
        if (item is Item.S) g3 += MI("الذهاب إلى الفنان", Icon.Mic) { Ui.npOpen = false; Ui.push(Route.ArtistR(item.song.artist)) }
        if (item is Item.Al) g3 += MI("الذهاب إلى الفنان", Icon.Mic) { Ui.push(Route.ArtistR(item.album.artist)) }
        if (item is Item.St) g3 += MI("عن المحطة", Icon.Info) { Ui.sheet = SheetReq.StationInfo(item.station) }
        g3 += MI(if (item is Item.S) "مشاركة الأغنية…" else "مشاركة…", Icon.Share) { Ui.share(ctx, item) }
        g += g3
        if (m.inLibrary && item is Item.Al) g += listOf(MI("حذف من المكتبة", Icon.Trash, danger = true) {
            Ui.confirm(
                "حذف «${item.album.title}» من المكتبة؟",
                "سيختفي الألبوم من مكتبة التطبيق فقط، ولن يُحذف أي ملف من جهازك. يمكنك إظهاره من الإعدادات.",
                "حذف",
            ) { Store.hideAlbum(item.album.id); Ui.toast(Icon.Trash, "حُذف من المكتبة") }
        })
        if (item is Item.Pl) g += listOf(MI("حذف القائمة", Icon.Trash, danger = true) {
            Ui.confirm("حذف «${item.pl.name}»؟", "ستُحذف القائمة نهائيًا، وتبقى الأغاني في مكتبتك.", "حذف") {
                Store.deletePlaylist(item.pl.id); Ui.pop(); Ui.toast(Icon.Trash, "حُذفت القائمة")
            }
        })
        g
    }
    val flat = groups.flatten()
    MenuBridge.actions = flat.map { it.run }

    val itemH = 44.dp
    val menuW = 250.dp
    val menuH = itemH * flat.size + 8.dp * (groups.size - 1)
    val appear = remember(m) { Animatable(0f) }
    LaunchedEffect(m) { appear.animateTo(1f, if (fx.reduceMotion) tween(180) else Motion.bouncy()) }

    with(density) {
        val b = m.bounds
        val screenW = d.width.toPx()
        val screenH = d.height.toPx()
        val top = d.safeTop.toPx() + 8.dp.toPx()
        val bottom = screenH - d.safeBottom.toPx() - 12.dp.toPx()
        val mh = menuH.toPx()
        val gap = 10.dp.toPx()
        val pv = m.viaLong && m.layer != null
        var shift = 0f
        val previewH = if (pv) b.height else 0f
        val menuTop: Float
        if (!pv) {
            menuTop = if (b.bottom + gap + mh <= bottom) b.bottom + gap else (b.top - gap - mh).coerceAtLeast(top)
        } else if (b.bottom + gap + mh <= bottom) {
            menuTop = b.bottom + gap
        } else if (b.top - gap - mh >= top && previewH > mh * 1.4f) {
            menuTop = b.top - gap - mh
        } else {
            // إزاحة المعاينة لأعلى حتى تتسع القائمة تحتها
            val need = b.bottom + gap + mh - bottom
            shift = -need.coerceAtMost(b.top - top).coerceAtLeast(0f)
            menuTop = (b.bottom + shift + gap).coerceAtMost(bottom - mh)
        }
        val rtlRight = b.right.coerceAtMost(screenW - 16.dp.toPx())
        val menuLeft = (rtlRight - menuW.toPx()).coerceIn(16.dp.toPx(), screenW - 16.dp.toPx() - menuW.toPx())
        val originY = if (menuTop >= b.bottom + shift) 0f else 1f

        Box(
            Modifier.fillMaxSize()
                .background(c.dim.copy(alpha = c.dim.alpha * appear.value.coerceIn(0f, 1f)))
                .pointerInput(Unit) { detectTapGestures { Ui.menu = null } },
        ) {
            if (pv) {
                val layer = m.layer!!
                val shape = if (m.circle) CircleShape else RoundedCornerShape(14.dp)
                Box(
                    Modifier
                        .offset { IntOffset(b.left.roundToInt(), (b.top + shift * appear.value).roundToInt()) }
                        .size(b.width.toDp(), b.height.toDp())
                        .graphicsLayer {
                            val k = 1f + .04f * appear.value
                            scaleX = k; scaleY = k
                            shadowElevation = 24.dp.toPx() * appear.value
                            this.shape = shape
                            clip = true
                        }
                        .background(c.bg)
                        .drawBehind { drawLayer(layer) }
                        .pointerInput(Unit) { detectTapGestures { } },
                )
            }
            Column(
                Modifier
                    .offset { IntOffset(menuLeft.roundToInt(), menuTop.roundToInt()) }
                    .width(menuW)
                    .graphicsLayer {
                        val k = .72f + .28f * appear.value
                        scaleX = k; scaleY = k
                        alpha = appear.value.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(1f, originY)
                    }
                    .glass(RoundedCornerShape(14.dp), c.menuFill, live = false, elevation = 24.dp)
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                var idx = 0
                groups.forEachIndexed { gi, g ->
                    if (gi > 0) Box(Modifier.fillMaxWidth().height(8.dp).background(c.menuBand))
                    g.forEachIndexed { ii, mi ->
                        val myIdx = idx++
                        val hl = Ui.hover == myIdx
                        Row(
                            Modifier.fillMaxWidth().height(itemH)
                                .onGloballyPositioned { Ui.menuRects[myIdx] = it.boundsInRoot() }
                                .background(if (hl) c.rowHl.copy(alpha = c.rowHl.alpha * 1.6f) else Color.Transparent)
                                .press(mi.label, 1f) { Ui.menu = null; mi.run() }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Txt(mi.label, T.callout, if (mi.danger) c.danger else c.text, Modifier.weight(1f))
                            Ic(mi.icon, if (mi.danger) c.danger else if (mi.accentIcon) c.accent else c.text, 20.dp)
                        }
                        if (ii < g.lastIndex) Box(Modifier.fillMaxWidth().height(.5.dp).background(c.sep))
                    }
                }
            }
        }
    }
}

// =====================================================================
// HUD: في المنتصف مع إزاحة −24، لا يعترض اللمس
// =====================================================================
@Composable
fun HudLayer() {
    val h = Ui.hud
    val c = LocalColors.current
    val fx = LocalFx.current
    val a = remember { Animatable(0f) }
    val pulse = remember { Animatable(1f) }
    var shown by remember { mutableStateOf(h) }
    LaunchedEffect(h?.id) {
        if (h == null) return@LaunchedEffect
        if (a.value > .5f) {
            shown = h
            pulse.snapTo(.94f); pulse.animateTo(1f, Motion.bouncy())
        } else {
            shown = h
            a.animateTo(1f, tween(if (fx.reduceMotion) 180 else 220))
        }
        delay(1200)
        a.animateTo(0f, tween(260))
        if (Ui.hud?.id == h.id) Ui.hud = null
    }
    val s = shown ?: return
    if (a.value <= 0.01f && Ui.hud == null) return
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .offset(y = (-24).dp)
                .graphicsLayer {
                    val k = (.84f + .16f * a.value) * pulse.value
                    scaleX = k; scaleY = k; alpha = a.value
                }
                .widthIn(min = 152.dp, max = 220.dp)
                .heightIn(min = 136.dp)
                .glass(RoundedCornerShape(18.dp), c.hudFill, live = false)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Ic(s.icon, c.text, 44.dp, stroke = 2f)
            Txt(s.text, T.sub, c.text, align = TextAlign.Center, maxLines = 3)
        }
    }
}

// =====================================================================
// نافذة التأكيد: 270، «إلغاء» SemiBold و«حذف» بلون الخطر
// =====================================================================
@Composable
fun AlertLayer() {
    val r = Ui.alert ?: return
    val c = LocalColors.current
    val a = remember(r) { Animatable(0f) }
    LaunchedEffect(r) { a.animateTo(1f, tween(200, easing = Motion.easeOut)) }
    Box(
        Modifier.fillMaxSize().background(c.dim.copy(alpha = c.dim.alpha * a.value))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(270.dp)
                .graphicsLayer { val k = 1.12f - .12f * a.value; scaleX = k; scaleY = k; alpha = a.value }
                .glass(RoundedCornerShape(14.dp), c.menuFill, live = false, elevation = 24.dp)
                .clip(RoundedCornerShape(14.dp)),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt(r.title, T.headline, align = TextAlign.Center, maxLines = 3)
                Spacer(Modifier.height(4.dp))
                Txt(r.body, T.footnote, c.text, align = TextAlign.Center, maxLines = 6)
            }
            Box(Modifier.fillMaxWidth().height(.5.dp).background(c.sep))
            Row(Modifier.fillMaxWidth().height(44.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().press("إلغاء", 1f) { Ui.alert = null }, contentAlignment = Alignment.Center) {
                    Txt("إلغاء", T.headline, c.accent)
                }
                Box(Modifier.width(.5.dp).fillMaxHeight().background(c.sep))
                Box(Modifier.weight(1f).fillMaxHeight().press(r.confirm, 1f) { Ui.alert = null; r.onConfirm() }, contentAlignment = Alignment.Center) {
                    Txt(r.confirm, T.body, c.danger)
                }
            }
        }
    }
}

// =====================================================================
// الورقة السفلية: 60% بمقبض 36×5
// =====================================================================
@Composable
fun SheetLayer() {
    val req = Ui.sheet
    val c = LocalColors.current
    val d = LocalDims.current
    val fx = LocalFx.current
    var shown by remember { mutableStateOf(req) }
    val a = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(req) {
        if (req != null) { shown = req; dragY.snapTo(0f); a.animateTo(1f, if (fx.reduceMotion) tween(180) else Motion.npOpen()) }
        else { a.animateTo(0f, Motion.npClose()); shown = null }
    }
    val s = shown ?: return
    val density = LocalDensity.current
    val h = d.height * .6f
    val hPx = with(density) { h.toPx() }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = a.value }.background(c.dim)
                .pointerInput(Unit) { detectTapGestures { Ui.sheet = null } },
        )
        Column(
            Modifier.align(Alignment.BottomCenter)
                .then(if (d.tablet) Modifier.width(560.dp) else Modifier.fillMaxWidth())
                .height(h)
                .graphicsLayer { translationY = hPx * (1f - a.value) + dragY.value }
                .glass(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp), c.menuFill, live = false, elevation = 20.dp)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Box(
                Modifier.fillMaxWidth().height(28.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragY.value > hPx * .25f) Ui.sheet = null
                                else scope.launch { dragY.animateTo(0f, Motion.soft()) }
                            },
                        ) { ch, dy -> ch.consume(); scope.launch { dragY.snapTo((dragY.value + dy).coerceAtLeast(0f)) } }
                    }
                    .semantics { contentDescription = "إغلاق"; onClick("إغلاق") { Ui.sheet = null; true } },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(36.dp, 5.dp).clip(RoundedCornerShape(2.5.dp)).background(c.text3)) }
            when (s) {
                is SheetReq.AddTo -> AddToSheet(s.songIds)
                is SheetReq.StationInfo -> StationSheet(s.station)
            }
        }
    }
}

@Composable
private fun AddToSheet(ids: List<Long>) {
    val c = LocalColors.current
    val ctx = LocalContext.current
    val pls by Store.playlists.collectAsState()
    val lib by MediaRepo.lib.collectAsState()
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    fun done(n: String) { Haptics.fire(ctx, Hap.Success); Ui.sheet = null; Ui.toast(Icon.Check, "أُضيفت إلى «$n»") }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Txt("إضافة إلى قائمة تشغيل", T.headline, modifier = Modifier.fillMaxWidth(), align = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        if (creating) {
            Row(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp)).background(c.fill3).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (name.isEmpty()) Txt("اسم القائمة", T.body, c.text3)
                    BasicTextField(
                        value = name, onValueChange = { name = it.take(60) }, singleLine = true,
                        textStyle = T.body.copy(color = c.text), cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val p = Store.createPlaylist(name, ids); done(p.name)
                        }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(Modifier.size(44.dp).press("إنشاء") { val p = Store.createPlaylist(name, ids); done(p.name) }, contentAlignment = Alignment.Center) {
                    Ic(Icon.Check, c.accent, 22.dp)
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(56.dp).press("قائمة تشغيل جديدة", .98f) { creating = true },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(c.fill2), contentAlignment = Alignment.Center) { Ic(Icon.Plus, c.accent, 24.dp) }
                Spacer(Modifier.width(12.dp))
                Txt("قائمة تشغيل جديدة…", T.body, c.accent)
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(pls, key = { it.id }) { p ->
                Row(
                    Modifier.fillMaxWidth().height(56.dp).press(p.name, .98f) { Store.addToPlaylist(p.id, ids); done(p.name) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val first = p.songIds.firstNotNullOfOrNull { lib.song(it) }
                    ArtImage(first?.let { ArtRef.AlbumArt(it.albumId, it.uri) } ?: ArtRef.Gen(p.name.hashCode()), Modifier.size(48.dp), RoundedCornerShape(6.dp), 48.dp, Icon.PList)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Txt(p.name, T.body)
                        Txt(songsCount(p.songIds.size), T.footnote, c.text2)
                    }
                }
            }
        }
    }
}

@Composable
private fun StationSheet(st: com.musiqa.app.data.Station) {
    val c = LocalColors.current
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArtImage(Track.of(st).art, Modifier.size(64.dp), RoundedCornerShape(12.dp), 64.dp, Icon.Radio)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Txt(st.name, T.title2, maxLines = 2)
                Txt(st.country.ifBlank { "محطة إذاعية" }, T.footnote, c.text2)
            }
        }
        Spacer(Modifier.height(16.dp))
        val rows = listOfNotNull(
            "الوسوم" to st.tags.joinToString("، ").ifBlank { "—" },
            "اللغة" to st.language.ifBlank { "—" },
            "الترميز" to (st.codec.ifBlank { "—" } + if (st.bitrate > 0) " · ${st.bitrate} kbps" else ""),
            "الأصوات في الدليل" to st.votes.toString(),
        )
        rows.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(k, T.body, c.text2, Modifier.width(140.dp))
                Txt(v, T.body, c.text, Modifier.weight(1f), maxLines = 2)
            }
            Box(Modifier.fillMaxWidth().height(.5.dp).background(c.sep))
        }
        Spacer(Modifier.height(12.dp))
        Txt("لا يوفّر الدليل المفتوح جدول برامج لهذه المحطة، لذلك تظهر بياناتها الفنية فقط.", T.footnote, c.text2, maxLines = 3)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).background(c.fill2)
                    .press("تشغيل", haptic = Hap.Soft) { Ui.sheet = null; Player.playTrack(Track.of(st), st.name) },
                contentAlignment = Alignment.Center,
            ) { Row(verticalAlignment = Alignment.CenterVertically) { Ic(Icon.Play, c.accent, 18.dp); Spacer(Modifier.width(6.dp)); Txt("تشغيل", T.headline, c.accent) } }
            if (st.homepage.startsWith("http")) {
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).background(c.fill2)
                        .press("الموقع") { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(st.homepage)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                    contentAlignment = Alignment.Center,
                ) { Row(verticalAlignment = Alignment.CenterVertically) { Ic(Icon.Globe, c.accent, 18.dp); Spacer(Modifier.width(6.dp)); Txt("الموقع", T.headline, c.accent) } }
            }
        }
    }
}

