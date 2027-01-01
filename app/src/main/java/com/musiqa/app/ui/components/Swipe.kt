package com.musiqa.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.musiqa.app.data.Track
import com.musiqa.app.player.Player
import com.musiqa.app.ui.LocalLook
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.Haptics
import com.musiqa.app.ui.theme.LocalFx
import kotlinx.coroutines.launch
import kotlin.math.abs

private class Trio(val prev: Track?, val cur: Track, val next: Track?)

/**
 * سحب أفقي حقيقي بين العناصر (أغاني أو محطات): العنصر الحالي يتحرك مع الإصبع،
 * والعنصر المجاور يدخل من الناحية الثانية في نفس اللحظة، ولما تعدّي العتبة يكمّل
 * الحركة ثم يتغيّر التشغيل. في RTL السحب يمينًا = التالي.
 * لو مفيش عنصر في الاتجاه ده، الحركة تبقى مطاطية وترجع مكانها.
 */
@Composable
fun TrackSwiper(
    modifier: Modifier = Modifier,
    content: @Composable (t: Track, current: Boolean) -> Unit,
) {
    val look = LocalLook.current
    val fx = LocalFx.current
    val ctx = LocalContext.current
    val ps by Player.state.collectAsState()
    @Suppress("UNUSED_VARIABLE") val q by Player.queue.collectAsState()
    val cur = Player.state.value.current ?: ps.current ?: return
    var frozen by remember { mutableStateOf<Trio?>(null) }
    val trio = frozen ?: Trio(Player.peekPrev(), cur, Player.peekNext())
    val trioNow = rememberUpdatedState(trio)
    val off = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fwd = if (rtl) 1f else -1f
    var w by remember { mutableIntStateOf(1) }
    val enabled = look.swipeTracks

    Box(
        modifier
            .onSizeChanged { w = it.width.coerceAtLeast(1) }
            .clipToBounds()
            .then(
                if (!enabled) Modifier else Modifier.pointerInput(rtl) {
                    val vt = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            vt.resetTracking()
                            frozen = trioNow.value
                        },
                        onDragCancel = {
                            scope.launch { off.animateTo(0f, spring(dampingRatio = .8f, stiffness = Spring.StiffnessMediumLow)); frozen = null }
                        },
                        onDragEnd = {
                            val t = frozen ?: trioNow.value
                            val v = vt.calculateVelocity().x
                            val o = off.value
                            val fast = 700.dp2px(density)
                            val toNext = t.next != null && o * fwd > 0f && (o * fwd > w * .32f || v * fwd > fast)
                            val toPrev = t.prev != null && o * fwd < 0f && (-o * fwd > w * .32f || -v * fwd > fast)
                            scope.launch {
                                when {
                                    toNext -> {
                                        off.animateTo(fwd * w, tween(if (fx.reduceMotion) 120 else 240, easing = FastOutSlowInEasing))
                                        Haptics.fire(ctx, Hap.Light)
                                        Player.next()
                                        frozen = null
                                        off.snapTo(0f)
                                    }
                                    toPrev -> {
                                        off.animateTo(-fwd * w, tween(if (fx.reduceMotion) 120 else 240, easing = FastOutSlowInEasing))
                                        Haptics.fire(ctx, Hap.Light)
                                        Player.previousTrack()
                                        frozen = null
                                        off.snapTo(0f)
                                    }
                                    else -> {
                                        off.animateTo(0f, spring(dampingRatio = .78f, stiffness = Spring.StiffnessMediumLow))
                                        frozen = null
                                    }
                                }
                            }
                        },
                    ) { ch, dx ->
                        ch.consume()
                        vt.addPosition(ch.uptimeMillis, ch.position)
                        val t = frozen ?: trioNow.value
                        val o = off.value + dx
                        val has = if (o * fwd > 0f) t.next != null else if (o * fwd < 0f) t.prev != null else true
                        val target = if (has) o.coerceIn(-w.toFloat(), w.toFloat())
                        else (off.value + dx * .25f).coerceIn(-w * .14f, w * .14f)
                        scope.launch { off.snapTo(target) }
                    }
                },
            ),
    ) {
        key(trio.cur.key, trio.cur.uid) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = off.value }) { content(trio.cur, true) }
        }
        if (enabled) {
            trio.next?.let { n ->
                key("n", n.key) {
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            translationX = off.value - fwd * w
                            alpha = if (off.value * fwd > 0f) 1f else 0f
                        },
                    ) { content(n, false) }
                }
            }
            trio.prev?.let { p ->
                key("p", p.key) {
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            translationX = off.value + fwd * w
                            alpha = if (off.value * fwd < 0f) 1f else 0f
                        },
                    ) { content(p, false) }
                }
            }
        }
    }
}

private fun Int.dp2px(density: Float): Float = this * density
