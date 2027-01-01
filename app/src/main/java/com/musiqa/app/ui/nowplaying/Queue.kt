package com.musiqa.app.ui.nowplaying

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.Track
import com.musiqa.app.player.Player
import com.musiqa.app.player.Repeat
import com.musiqa.app.player.Section
import com.musiqa.app.ui.components.ArtImage
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.R6
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.Haptics
import com.musiqa.app.ui.theme.NP
import com.musiqa.app.ui.theme.T
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** حبة وضع (عشوائي · تكرار · تشغيل تلقائي): بيضاء 0.88 عند التفعيل بحبر من لون الغلاف. */
@Composable
private fun ModePill(icon: Icon, label: String, on: Boolean, ink: Color, badge: String? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (on) NP.pill else NP.btn)
            .press(label, .94f, Hap.Light, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ic(icon, if (on) ink else NP.text, 20.dp, stroke = 2f)
            if (badge != null) Txt(badge, T.caption2, if (on) ink else NP.text)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QueuePanel(ink: Color, modifier: Modifier = Modifier) {
    val q by Player.queue.collectAsState()
    var history by remember { mutableStateOf(false) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModePill(Icon.Shuffle, if (q.shuffle) "إيقاف العشوائي" else "تشغيل عشوائي", q.shuffle, ink, modifier = Modifier.weight(1f)) { Player.setShuffle(!q.shuffle) }
            ModePill(
                Icon.Repeat, when (q.repeat) { Repeat.Off -> "تكرار: متوقف"; Repeat.All -> "تكرار الكل"; Repeat.One -> "تكرار أغنية واحدة" },
                q.repeat != Repeat.Off, ink, badge = if (q.repeat == Repeat.One) "1" else null, modifier = Modifier.weight(1f),
            ) { Player.cycleRepeat() }
            ModePill(Icon.Inf, if (q.autoplay) "إيقاف التشغيل التلقائي" else "تشغيل تلقائي", q.autoplay, ink, modifier = Modifier.weight(1f)) { Player.setAutoplay(!q.autoplay) }
        }
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.heightIn(min = 44.dp).press(if (history) "إخفاء السجل" else "السجل", .95f) { history = !history }, contentAlignment = Alignment.Center) {
                Txt(if (history) "قائمة الانتظار" else "السجل", T.sub, NP.text)
            }
            Spacer(Modifier.weight(1f))
            if (history && q.history.isNotEmpty()) {
                Box(Modifier.heightIn(min = 44.dp).press("مسح السجل", .95f) { Player.clearHistory() }, contentAlignment = Alignment.Center) { Txt("مسح", T.sub, NP.text2) }
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (history) {
                if (q.history.isEmpty()) item("eh") { QEmpty("لا سجل بعد", "ما تستمع إليه في هذه الجلسة يظهر هنا.") }
                itemsIndexed(q.history.asReversed(), key = { _, t -> "h${t.uid}" }) { _, t ->
                    QRow(t, Section.History, -1, 0, dim = false, reorder = false)
                }
                return@LazyColumn
            }
            if (q.next.isNotEmpty()) {
                item("hn") { QHeader("التالي", null) }
                itemsIndexed(q.next, key = { _, t -> "n${t.uid}" }) { i, t -> QRow(t, Section.Next, i, q.next.size) }
            }
            if (q.ctx.isNotEmpty()) {
                item("hc") { QHeader("متابعة التشغيل", q.ctxName.ifBlank { null }?.let { "من: $it" }) }
                itemsIndexed(q.ctx, key = { _, t -> "c${t.uid}" }) { i, t -> QRow(t, Section.Ctx, i, q.ctx.size) }
            }
            if (q.auto.isNotEmpty()) {
                item("ha") { QHeader("تشغيل تلقائي", if (q.autoplay) "اقتراحات مشابهة من مكتبتك" else "متوقف") }
                itemsIndexed(q.auto, key = { _, t -> "a${t.uid}" }) { i, t -> QRow(t, Section.Auto, i, q.auto.size, dim = !q.autoplay) }
            }
            if (q.next.isEmpty() && q.ctx.isEmpty() && q.auto.isEmpty()) item("e") { QEmpty("لا شيء بعد هذه", "اضغط مطولًا على أي أغنية واختر «تشغيل التالي».") }
            item("sp") { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun QEmpty(t: String, b: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Txt(t, T.headline, NP.text)
        Spacer(Modifier.height(4.dp))
        Txt(b, T.footnote, NP.text2, maxLines = 3)
    }
}

@Composable
private fun QHeader(t: String, sub: String?) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp)) {
        Txt(t, T.headline, NP.text)
        if (sub != null) Txt(sub, T.footnote, NP.text2)
    }
}

/** صف 56: سحب أفقي للحذف، ومقبض للسحب وإعادة الترتيب. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LazyItemScope.QRow(t: Track, sec: Section, index: Int, count: Int, dim: Boolean = false, reorder: Boolean = true) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val swipe = remember(t.uid) { Animatable(0f) }
    var drag by remember(t.uid) { mutableFloatStateOf(0f) }
    var dragging by remember(t.uid) { mutableStateOf(false) }
    val rowPx = with(density) { 56.dp.toPx() }
    Box(
        Modifier.fillMaxWidth().height(56.dp)
            .animateItem()
            .graphicsLayer {
                translationY = if (dragging) drag else 0f
                shadowElevation = if (dragging) 16f else 0f
            }
            .semantics {
                customActions = listOfNotNull(
                    CustomAccessibilityAction("حذف") { Player.remove(sec, t.uid); true },
                    if (reorder && index > 0) CustomAccessibilityAction("تحريك لأعلى") { Player.move(sec, index, index - 1); true } else null,
                    if (reorder && index < count - 1) CustomAccessibilityAction("تحريك لأسفل") { Player.move(sec, index, index + 1); true } else null,
                )
            },
    ) {
        // خلفية الحذف
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(Color(0xFFFF453A).copy(alpha = (abs(swipe.value) / 200f).coerceIn(0f, 1f))), contentAlignment = Alignment.CenterEnd) {
            Ic(Icon.Trash, Color.White, 22.dp, modifier = Modifier.padding(horizontal = 18.dp))
        }
        Row(
            Modifier.fillMaxSize()
                .graphicsLayer { translationX = swipe.value; alpha = if (dim) .5f else 1f }
                .background(if (dragging) Color.White.copy(alpha = .10f) else Color.Transparent, RoundedCornerShape(8.dp))
                .pointerInput(t.uid) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (abs(swipe.value) > size.width * .38f) {
                                    swipe.animateTo(if (swipe.value > 0) size.width.toFloat() else -size.width.toFloat())
                                    Haptics.fire(ctx, Hap.Medium)
                                    Player.remove(sec, t.uid)
                                } else swipe.animateTo(0f)
                            }
                        },
                    ) { ch, dx -> ch.consume(); scope.launch { swipe.snapTo(swipe.value + dx) } }
                }
                .press(t.title, 1f) { Player.jumpTo(sec, t.uid) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtImage(t.art, Modifier.size(44.dp), R6, 44.dp, if (t.isLive) Icon.Radio else Icon.Note)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Txt(t.title, T.body, NP.text)
                Txt(t.artist, T.footnote, NP.text2)
            }
            if (reorder) {
                Box(
                    Modifier.size(44.dp).pointerInput(t.uid, index) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragging = true; drag = 0f; Haptics.fire(ctx, Hap.Medium) },
                            onDragEnd = {
                                val shift = (drag / rowPx).roundToInt()
                                val to = (index + shift).coerceIn(0, count - 1)
                                dragging = false; drag = 0f
                                if (to != index) Player.move(sec, index, to)
                            },
                            onDragCancel = { dragging = false; drag = 0f },
                        ) { ch, d -> ch.consume(); drag += d.y }
                    },
                    contentAlignment = Alignment.Center,
                ) { Ic(Icon.Handle, NP.text2, 22.dp) }
            }
        }
    }
}
