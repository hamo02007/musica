package com.musiqa.app.ui.nowplaying

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musiqa.app.data.LyricLine
import com.musiqa.app.data.Lyrics
import com.musiqa.app.data.LyricsRepo
import com.musiqa.app.data.PerfMode
import com.musiqa.app.data.Store
import com.musiqa.app.data.Track
import com.musiqa.app.player.Player
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.Haptics
import com.musiqa.app.ui.theme.LocalFx
import com.musiqa.app.ui.theme.NP
import com.musiqa.app.ui.theme.T
import com.musiqa.app.ui.theme.ts
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

sealed interface LyricsState {
    data object Loading : LyricsState
    data class Ready(val l: Lyrics) : LyricsState
    data object None : LyricsState
    data object Offline : LyricsState
    data object Instrumental : LyricsState
    data object Live : LyricsState
}

@Composable
fun rememberLyrics(t: Track?): LyricsState {
    val ctx = LocalContext.current
    var st by remember(t?.key) { mutableStateOf<LyricsState>(LyricsState.Loading) }
    LaunchedEffect(t?.key) {
        val s = t?.song
        st = when {
            t == null -> LyricsState.None
            s == null -> LyricsState.Live
            else -> when (val r = LyricsRepo.get(ctx, s, Store.settings.value.onlineLyrics)) {
                is LyricsRepo.Result.Found -> if (r.lyrics.lines.isEmpty()) LyricsState.None else LyricsState.Ready(r.lyrics)
                LyricsRepo.Result.None -> LyricsState.None
                LyricsRepo.Result.Offline -> LyricsState.Offline
                LyricsRepo.Result.Instrumental -> LyricsState.Instrumental
            }
        }
    }
    return st
}

/** موضع التشغيل بتحديث كل [ms]، معزول حتى لا يعيد رسم الشاشة كلها. */
@Composable
fun rememberPosition(ms: Long = 100L): State<Long> {
    val pos = remember { mutableStateOf(Player.positionMs()) }
    LaunchedEffect(ms) {
        while (true) {
            pos.value = Player.positionMs()
            delay(ms)
        }
    }
    return pos
}

@Composable
fun LyricsPanel(t: Track?, state: LyricsState, modifier: Modifier = Modifier, big: Boolean = false) {
    Box(modifier) {
        when (state) {
            LyricsState.Loading -> Column(Modifier.padding(top = 40.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                listOf(.8f, .6f, .72f, .5f).forEach { w ->
                    Box(Modifier.fillMaxWidth(w).height(26.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = .10f)))
                }
            }
            LyricsState.None -> LyricsEmpty(Icon.Lyrics, "لا كلمات لهذه الأغنية", "لم نجد كلمات متزامنة لها في قاعدة LRCLIB.")
            LyricsState.Offline -> LyricsEmpty(Icon.Globe, "لا يوجد اتصال", "اتصل بالإنترنت مرة واحدة لجلب الكلمات، وبعدها تظهر بلا اتصال.")
            LyricsState.Instrumental -> LyricsEmpty(Icon.Wave, "موسيقى بلا كلمات", "هذه مقطوعة موسيقية.")
            LyricsState.Live -> LyricsEmpty(Icon.Radio, "بث مباشر", "الكلمات غير متاحة للمحطات الإذاعية.")
            is LyricsState.Ready -> if (state.l.synced) SyncedLyrics(state.l.lines, big) else PlainLyrics(state.l.lines, big)
        }
    }
}

@Composable
private fun LyricsEmpty(icon: Icon, title: String, body: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Ic(icon, NP.text2, 44.dp, stroke = 1.7f)
        Spacer(Modifier.height(12.dp))
        Txt(title, T.title2, NP.text, align = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Txt(body, T.body, NP.text2, align = TextAlign.Center, maxLines = 4)
    }
}

private fun lineStyle(rtl: Boolean, big: Boolean) = ts(if (big) 32 else 28, 1, androidx.compose.ui.text.font.FontWeight.Bold).copy(
    lineHeight = (if (big) 32 else 28).sp * (if (rtl) 1.34f else 1.22f),
    textDirection = if (rtl) TextDirection.Rtl else TextDirection.Ltr,
    textAlign = TextAlign.Start,
)

@Composable
private fun PlainLyrics(lines: List<LyricLine>, big: Boolean) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Txt("كلمات غير متزامنة", T.footnote, NP.text2)
        lines.forEach { l ->
            BasicText(l.text, style = lineStyle(l.rtl, big).copy(color = NP.text.copy(alpha = .86f), fontSize = (if (big) 26 else 22).sp))
        }
        Spacer(Modifier.height(120.dp))
    }
}

/**
 * الكلمات المتزامنة: السطر النشط عند 30% من الارتفاع، وتمرير موجي (500ms + 35ms لكل سطر)،
 * وعمق ميدان حسب المسافة، وتلوين حرف بحرف داخل السطر النشط، وتصفح يدوي يعود بعد 2.5 ثانية.
 */
@Composable
private fun SyncedLyrics(lines: List<LyricLine>, big: Boolean) {
    val ctx = LocalContext.current
    val fx = LocalFx.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val posState = rememberPosition(90L)
    val active by remember(lines) {
        derivedStateOf {
            var i = -1
            val p = posState.value + 150
            for (k in lines.indices) if (lines[k].timeMs <= p) i = k else break
            i
        }
    }
    val tops = remember(lines) { FloatArray(lines.size + 1) }
    var measured by remember(lines) { mutableStateOf(0) }
    val offs = remember(lines) { List(lines.size) { Animatable(0f) } }
    val manual = remember(lines) { Animatable(0f) }
    var browsing by remember { mutableStateOf(false) }
    var browseJob by remember { mutableStateOf<Job?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = with(density) { maxHeight.toPx() }
        // الموجة: كل سطر يلحق بالهدف بتأخير 35ms × بعده عن السطر النشط
        LaunchedEffect(active, measured, h) {
            if (measured == 0) return@LaunchedEffect
            if (active >= 0) Haptics.fire(ctx, Hap.Select)
            val a = active.coerceAtLeast(0)
            val target = -(tops[a] - h * .30f)
            offs.forEachIndexed { i, an ->
                val dist = abs(i - a)
                if (fx.reduceMotion || dist > 14) { launch { an.snapTo(target) } }
                else launch {
                    delay(35L * dist)
                    an.animateTo(target, spring(dampingRatio = .86f, stiffness = 140f))
                }
            }
        }
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // قناع تلاشٍ أعلى وأسفل
                    drawRect(Brush.verticalGradient(0f to Color.Transparent, 48.dp.toPx() / size.height to Color.Black, 1f - 72.dp.toPx() / size.height to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                }
                .pointerInput(lines) {
                    detectVerticalDragGestures(
                        onDragStart = { browsing = true; browseJob?.cancel() },
                        onDragEnd = {
                            browseJob = scope.launch {
                                delay(2500)
                                browsing = false
                                manual.animateTo(0f, spring(dampingRatio = .9f, stiffness = 120f))
                            }
                        },
                    ) { ch, dy ->
                        ch.consume()
                        scope.launch { manual.snapTo(manual.value + dy) }
                    }
                },
        ) {
            Column(Modifier.fillMaxWidth()) {
                lines.forEachIndexed { i, l ->
                    val gap = if (i + 1 < lines.size) lines[i + 1].timeMs - l.timeMs else 6000L
                    Box(
                        Modifier.fillMaxWidth()
                            .onPlaced {
                                val y = it.positionInParent().y
                                if (tops[i] != y) {
                                    tops[i] = y
                                    if (i == lines.lastIndex || measured == 0) measured++
                                }
                            }
                            .graphicsLayer {
                                translationY = offs[i].value + manual.value
                                val dist = abs(i - active.coerceAtLeast(0))
                                alpha = when {
                                    i == active -> 1f
                                    browsing -> .6f
                                    else -> .34f
                                }
                                val r = if (browsing || i == active) 0f else blurFor(fx.perf, fx.lyricBlur, dist)
                                renderEffect = if (r > 0f) BlurEffect(r, r, TileMode.Decal) else null
                            }
                            .pointerInput(l.timeMs) {
                                detectTapGestures {
                                    Player.seekTo(l.timeMs)
                                    browsing = false
                                    scope.launch { manual.animateTo(0f, tween(300)) }
                                }
                            }
                            .padding(vertical = if (big) 12.dp else 10.dp),
                    ) {
                        if (l.text.isBlank()) InstrumentalDots(i == active)
                        else if (i == active) ActiveLine(l, gap, big, posState)
                        else BasicText(l.text, style = lineStyle(l.rtl, big).copy(color = NP.text))
                    }
                }
                Spacer(Modifier.height(with(density) { (h * .7f).toDp() }))
            }
        }
    }
}

private fun blurFor(perf: PerfMode, allowed: Boolean, dist: Int): Float {
    if (!allowed) return 0f
    return when (perf) {
        PerfMode.High -> when (dist) { 0 -> 0f; 1 -> 1.2f; 2 -> 2.4f; else -> 3.8f }
        PerfMode.Balanced -> when (dist) { 0 -> 0f; 1 -> 1.2f; 2 -> 1.5f; else -> 0f }
        PerfMode.Lite -> 0f
    }
}

/** السطر النشط: يتلوّن حرفًا حرفًا مع حافة ناعمة من ثلاثة أحرف. */
@Composable
private fun ActiveLine(l: LyricLine, gap: Long, big: Boolean, posState: State<Long>) {
    val pos = posState.value
    val span = gap.coerceIn(800L, 7000L).toFloat()
    val prog = ((pos - l.timeMs) / span).coerceIn(0f, 1f)
    val n = l.text.length
    val fill = prog * (n + 3)
    val txt: AnnotatedString = buildAnnotatedString {
        append(l.text)
        var j = 0
        while (j < n) {
            val a = ((fill - j) / 3f).coerceIn(0f, 1f)
            val alpha = .42f + .58f * a
            addStyle(SpanStyle(color = Color.White.copy(alpha = alpha)), j, j + 1)
            j++
        }
    }
    BasicText(txt, style = lineStyle(l.rtl, big))
}

@Composable
private fun InstrumentalDots(active: Boolean) {
    val rm = LocalFx.current.reduceMotion
    val tr = rememberInfiniteTransition(label = "dots")
    val k by tr.animateFloat(.7f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "k")
    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(3) { i ->
            Box(
                Modifier.size(10.dp).graphicsLayer {
                    val s = if (active && !rm) k - i * .08f else .8f
                    scaleX = s; scaleY = s
                    alpha = if (active) 1f else .5f
                }.clip(CircleShape).background(Color.White),
            )
        }
    }
}
