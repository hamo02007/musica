package com.musiqa.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.musiqa.app.ui.Tab
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.LocalFx
import com.musiqa.app.ui.theme.Motion
import com.musiqa.app.ui.theme.T
import kotlinx.coroutines.launch
import kotlin.math.sqrt

private fun sstep(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

/** يقرأ مقدار التمرير (بالبكسل) للعنصر الأول، ويعيد قيمة كبيرة إذا تجاوزه. */
fun LazyListState.topScroll(): Int = if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset else 100_000

/**
 * هيكل الصفحة: قائمة Lazy، وعنوان كبير أو رأس ممتد، وريشة علوية وعنوان مدمج،
 * ورأس مطاطي عند السحب لأسفل من القمة، وتصغير الكروم حسب قواعد DESIGN_SYSTEM §10.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Page(
    inlineTitle: String,
    tab: Tab?,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    back: Boolean = false,
    heroH: Dp = 0.dp,
    heroTint: Color? = null,
    topSpacer: Boolean = true,
    topActions: (@Composable () -> Unit)? = null,
    content: LazyListScope.(pull: () -> Float) -> Unit,
) {
    val c = LocalColors.current
    val d = LocalDims.current
    val fx = LocalFx.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val pull = remember { Animatable(0f) }
    val heroPx = with(density) { heroH.toPx() }
    val hasHero = heroH > 0.dp

    // إعادة الصفحة لأعلاها عند الضغط على التبويب النشط
    if (tab != null) {
        val sig = Ui.scrollTop[tab] ?: 0
        LaunchedEffect(sig) { if (sig > 0) { if (fx.reduceMotion) state.scrollToItem(0) else state.animateScrollToItem(0) } }
    }

    val conn = remember(state) {
        object : NestedScrollConnection {
            var acc = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pull.value > 0f && available.y < 0f) {
                    val take = maxOf(available.y, -pull.value)
                    scope.launch { pull.snapTo(pull.value + take) }
                    return Offset(0f, take)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // تتبع الكروم
                val dy = -consumed.y
                if (dy != 0f) {
                    if (dy > 0 != acc > 0) acc = 0f
                    acc += dy
                    val y = with(density) { state.topScroll().toFloat() / density.density }
                    val nearEnd = !state.canScrollForward
                    if (!Ui.searchActive) {
                        if (!Ui.chromeMin) {
                            if (y > 72 && acc / density.density >= 28 && !nearEnd) Ui.chromeMin = true
                        } else if (acc / density.density <= -18 || y <= 24 || nearEnd) {
                            Ui.chromeMin = false
                        }
                    }
                }
                // الرأس المطاطي: سحب لأسفل عند القمة
                if (available.y > 0f && source == NestedScrollSource.UserInput && !state.canScrollBackward) {
                    val p = pull.value
                    val max = with(density) { 220.dp.toPx() }
                    val resist = 1f - sqrt((p / max).coerceIn(0f, 1f))
                    val add = available.y * .55f * resist
                    scope.launch { pull.snapTo((p + add).coerceAtMost(max)) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pull.value > 0f) {
                    pull.animateTo(0f, Motion.bouncy())
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (pull.value > 0f) pull.animateTo(0f, Motion.bouncy())
                return Velocity.Zero
            }
        }
    }

    val threshold = if (hasHero) heroH.value - 90f else 0f

    Box(modifier.fillMaxSize().background(c.bg)) {
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
            LazyColumn(
                state = state,
                modifier = Modifier.fillMaxSize().nestedScroll(conn).graphicsLayer { translationY = pull.value },
                contentPadding = PaddingValues(bottom = 190.dp),
            ) {
                if (!hasHero && topSpacer) item(key = "__top", contentType = "spacer") { Spacer(Modifier.height(d.safeTop + 44.dp)) }
                content { pull.value }
            }
        }

        // الريشة العلوية (Z2): تدرج من لون الخلفية، بلا تمويه. القيم تُقرأ في مرحلة الرسم فقط.
        fun featherA(): Float { val y = state.topScroll() / density.density; return if (hasHero) sstep(threshold, threshold + 40f, y) else sstep(6f, 44f, y) }
        fun inlineA(): Float { val y = state.topScroll() / density.density; return if (hasHero) sstep(threshold + 10f, threshold + 30f, y) else sstep(34f, 52f, y) }
        val pastHero by remember(state, hasHero) { derivedStateOf { hasHero && featherA() >= .5f } }
        Box(
            Modifier.fillMaxWidth().height(d.safeTop + 68.dp)
                .graphicsLayer { alpha = featherA() }
                .background(Brush.verticalGradient(0f to (heroTint ?: c.bg), .66f to (heroTint ?: c.bg), 1f to Color.Transparent)),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = d.safeTop).height(44.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (back) {
                val onHero = hasHero && !pastHero
                RoundBtn(
                    Icon.Back, "رجوع", if (onHero) Color.White else c.accent,
                    bg = if (onHero) Color.Black.copy(alpha = .32f) else Color.Transparent, iconSize = 22.dp,
                ) { Ui.pop() }
            } else Spacer(Modifier.width(44.dp))
            Box(Modifier.weight(1f).graphicsLayer { alpha = inlineA() }, contentAlignment = Alignment.Center) {
                Txt(inlineTitle, T.headline, if (heroTint != null) Color.White else c.text, align = TextAlign.Center)
            }
            if (topActions != null) topActions() else Spacer(Modifier.width(44.dp))
        }
    }
}

/** العنوان الكبير مع زر الإعدادات (لا حسابات في التطبيق). */
@Composable
fun LargeTitle(title: String, state: LazyListState, onSettings: (() -> Unit)?) {
    val d = LocalDims.current
    val c = LocalColors.current
    val density = LocalDensity.current
    Row(
        Modifier.fillMaxWidth().height(52.dp).padding(horizontal = d.e),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(
            title, T.largeTitle, c.text,
            Modifier.weight(1f).graphicsLayer {
                val y = state.topScroll() / density.density
                alpha = 1f - sstep(14f, 40f, y)
            },
        )
        if (onSettings != null) {
            Box(
                Modifier.size(44.dp).graphicsLayer {
                    val y = state.topScroll() / density.density
                    val k = sstep(12f, 38f, y)
                    alpha = 1f - k; scaleX = 1f - .14f * k; scaleY = 1f - .14f * k
                }.press("الإعدادات", .9f) { onSettings() },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(34.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF8E8E93), Color(0xFF48484A)))),
                    contentAlignment = Alignment.Center,
                ) { Ic(Icon.Gear, Color.White, 20.dp) }
            }
        }
    }
}

