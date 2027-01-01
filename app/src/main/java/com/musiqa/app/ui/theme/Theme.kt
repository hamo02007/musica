package com.musiqa.app.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musiqa.app.data.PerfMode
import com.musiqa.app.data.Settings

// ---------------- الألوان (DESIGN_SYSTEM §2) ----------------
@Immutable
data class Colors(
    val dark: Boolean,
    val accent: Color,
    val bg: Color,
    val bg2: Color,
    val bg3: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val sep: Color,
    val fill2: Color,
    val fill3: Color,
    val danger: Color,
    val success: Color,
    val tabFill: Color,
    val miniFill: Color,
    val menuFill: Color,
    val hudFill: Color,
    val pillSel: Color,
    val rowHl: Color,
    val menuBand: Color,
    val dim: Color,
    val rim: Color,
)

fun colorsFor(dark: Boolean, hc: Boolean): Colors = if (dark) Colors(
    dark = true,
    accent = if (hc) Color(0xFFFF6482) else Color(0xFFFA2D48),
    bg = Color(0xFF000000), bg2 = Color(0xFF1C1C1E), bg3 = Color(0xFF2C2C2E),
    text = Color.White,
    text2 = if (hc) Color(0xFFEBEBF5).copy(alpha = .80f) else Color(0xFFEBEBF5).copy(alpha = .60f),
    text3 = Color(0xFFEBEBF5).copy(alpha = .30f),
    sep = if (hc) Color(0xFF8E8E93) else Color(0xFF545458).copy(alpha = .60f),
    fill2 = Color(0xFF787880).copy(alpha = .32f), fill3 = Color(0xFF767680).copy(alpha = .24f),
    danger = Color(0xFFFF453A), success = Color(0xFF30D158),
    tabFill = Color(0xFF1C1C20).copy(alpha = .66f), miniFill = Color(0xFF1C1C20).copy(alpha = .68f),
    menuFill = Color(0xFF262628).copy(alpha = .78f), hudFill = Color(0xFF2C2C2E).copy(alpha = .78f),
    pillSel = Color.White.copy(alpha = .14f), rowHl = Color.White.copy(alpha = .08f),
    menuBand = Color.Black.copy(alpha = .28f), dim = Color.Black.copy(alpha = .48f),
    rim = Color.White.copy(alpha = .22f),
) else Colors(
    dark = false,
    accent = if (hc) Color(0xFFD70015) else Color(0xFFFA243C),
    bg = Color.White, bg2 = Color(0xFFF2F2F7), bg3 = Color.White,
    text = Color.Black,
    text2 = if (hc) Color(0xFF3C3C43).copy(alpha = .85f) else Color(0xFF3C3C43).copy(alpha = .60f),
    text3 = Color(0xFF3C3C43).copy(alpha = .30f),
    sep = if (hc) Color(0xFF8E8E93) else Color(0xFF3C3C43).copy(alpha = .29f),
    fill2 = Color(0xFF787880).copy(alpha = .16f), fill3 = Color(0xFF767680).copy(alpha = .12f),
    danger = Color(0xFFFF3B30), success = Color(0xFF34C759),
    tabFill = Color.White.copy(alpha = .74f), miniFill = Color.White.copy(alpha = .78f),
    menuFill = Color(0xFFFAFAFA).copy(alpha = .84f), hudFill = Color(0xFFF8F8F8).copy(alpha = .88f),
    pillSel = Color.Black.copy(alpha = .07f), rowHl = Color.Black.copy(alpha = .06f),
    menuBand = Color.Black.copy(alpha = .06f), dim = Color.Black.copy(alpha = .30f),
    rim = Color.White.copy(alpha = .70f),
)

/** ألوان شاشة التشغيل (ثابتة على الداكن). */
object NP {
    val text = Color.White
    val text2 = Color.White.copy(alpha = .68f)
    val track = Color.White.copy(alpha = .22f)
    val fill = Color.White.copy(alpha = .82f)
    val btn = Color.White.copy(alpha = .14f)
    val pill = Color.White.copy(alpha = .88f)
}

// ---------------- الخطوط (DESIGN_SYSTEM §3) ----------------
object Fonts {
    var arabic: FontFamily = FontFamily.Default
        private set
    var latin: FontFamily = FontFamily.Default
        private set
    private var loaded = false

    /** الخطوط تُضاف للمشروع أثناء البناء السحابي؛ وإن غابت يُستخدم خط النظام. */
    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val files = runCatching { ctx.assets.list("fonts")?.toSet() ?: emptySet() }.getOrDefault(emptySet())
        fun f(name: String, w: FontWeight): androidx.compose.ui.text.font.Font? =
            if (name in files) androidx.compose.ui.text.font.Font(path = "fonts/$name", assetManager = ctx.assets, weight = w) else null
        val ar = listOfNotNull(
            f("IBMPlexSansArabic-Regular.ttf", FontWeight.Normal),
            f("IBMPlexSansArabic-Medium.ttf", FontWeight.Medium),
            f("IBMPlexSansArabic-SemiBold.ttf", FontWeight.SemiBold),
            f("IBMPlexSansArabic-Bold.ttf", FontWeight.Bold),
        )
        if (ar.size == 4) arabic = FontFamily(ar)
        val la = listOfNotNull(
            f("Inter-Regular.ttf", FontWeight.Normal),
            f("Inter-Medium.ttf", FontWeight.Medium),
            f("Inter-SemiBold.ttf", FontWeight.SemiBold),
            f("Inter-Bold.ttf", FontWeight.Bold),
        )
        if (la.size == 4) latin = FontFamily(la)
    }
}

private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

fun ts(size: Int, line: Int, w: FontWeight, latin: Boolean = false): TextStyle = TextStyle(
    fontFamily = if (latin) Fonts.latin else Fonts.arabic,
    fontSize = size.sp, lineHeight = line.sp, fontWeight = w,
    lineHeightStyle = trim,
    fontFeatureSettings = "tnum",
)

object T {
    val largeTitle get() = ts(34, 41, FontWeight.Bold)
    val title1 get() = ts(28, 34, FontWeight.Bold)
    val title2 get() = ts(22, 28, FontWeight.Bold)
    val title3 get() = ts(20, 25, FontWeight.Normal)
    val headline get() = ts(17, 22, FontWeight.SemiBold)
    val body get() = ts(17, 22, FontWeight.Normal)
    val callout get() = ts(16, 21, FontWeight.Normal)
    val sub get() = ts(15, 20, FontWeight.Medium)
    val footnote get() = ts(13, 18, FontWeight.Normal)
    val caption1 get() = ts(12, 16, FontWeight.Medium)
    val caption2 get() = ts(11, 13, FontWeight.SemiBold)
    val tab get() = ts(10, 12, FontWeight.Medium)
    val num get() = ts(12, 16, FontWeight.Medium, latin = true)
}

// ---------------- التخطيط (التابلت W ≥ 600) ----------------
@Immutable
data class Dims(
    val width: Dp,
    val height: Dp,
    val tablet: Boolean,
    val e: Dp,
    val cols: Int,
    val safeTop: Dp,
    val safeBottom: Dp,
) {
    val landscape get() = width > height
    /** عرض بطاقة في شبكة بعدد أعمدة معين. */
    fun cell(cols: Int, gap: Dp = 12.dp): Dp = (width - e * 2 - gap * (cols - 1)) / cols
    /** حجم العنصر في الصفوف الأفقية: على الهاتف بالمقاس المرجعي، وعلى التابلت حسب الأعمدة. */
    fun scaled(phone: Dp): Dp = if (!tablet) phone else phone * 1.12f
}

fun dimsFor(w: Dp, h: Dp, top: Dp, bottom: Dp): Dims {
    val tablet = w >= 600.dp
    val cols = when {
        !tablet -> 2
        w >= 1100.dp -> 5
        w >= 840.dp -> 4
        else -> 3
    }
    return Dims(w, h, tablet, if (tablet) 32.dp else 20.dp, cols, top, bottom)
}

// ---------------- الإعدادات الفعالة ----------------
@Immutable
data class Fx(
    val perf: PerfMode,
    val reduceMotion: Boolean,
    val reduceTransparency: Boolean,
    val haptics: Boolean,
) {
    /** عدد طبقات التمويه الحي المسموحة (3/2/0). */
    val liveBlur: Boolean get() = !reduceTransparency && perf != PerfMode.Lite && Build.VERSION.SDK_INT >= 31
    val meshAnimated: Boolean get() = !reduceMotion && perf != PerfMode.Lite
    val lyricBlur: Boolean get() = perf != PerfMode.Lite && Build.VERSION.SDK_INT >= 31
}

val LocalColors = staticCompositionLocalOf { colorsFor(true, false) }
val LocalDims = staticCompositionLocalOf { dimsFor(390.dp, 844.dp, 24.dp, 16.dp) }
val LocalFx = staticCompositionLocalOf { Fx(PerfMode.Balanced, false, false, true) }

@Composable
fun MusiqaTheme(dark: Boolean, s: Settings, sysReduceMotion: Boolean, dims: Dims, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalColors provides colorsFor(dark, s.highContrast),
        LocalDims provides dims,
        LocalFx provides Fx(s.perf, s.reduceMotion || sysReduceMotion, s.reduceTransparency, s.haptics),
        content = content,
    )
}

// ---------------- الحركة (DESIGN_SYSTEM §8) ----------------
object Motion {
    val npEase = CubicBezierEasing(.32f, .72f, 0f, 1f)
    val uiEase = CubicBezierEasing(.25f, .9f, .3f, 1f)
    val easeOut = CubicBezierEasing(0f, 0f, .58f, 1f)
    fun <T> npOpen() = tween<T>(340, easing = npEase)
    fun <T> npClose() = tween<T>(315, easing = npEase)
    fun <T> chrome() = tween<T>(340, easing = uiEase)
    fun <T> push() = spring<T>(dampingRatio = .92f, stiffness = 380f)
    fun <T> bouncy() = spring<T>(dampingRatio = .62f, stiffness = 420f)
    fun <T> soft() = spring<T>(dampingRatio = .82f, stiffness = Spring.StiffnessMediumLow)
    fun <T> fade() = tween<T>(190)
}

// ---------------- الاهتزاز (خريطة §8) مع تهدئة 40ms ----------------
enum class Hap { Light, Medium, Soft, Select, Success }

object Haptics {
    private var last = 0L
    var enabled = true

    fun fire(ctx: Context, k: Hap) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        if (now - last < 40) return
        last = now
        val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION") ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (v == null || !v.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                val e = when (k) {
                    Hap.Light -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                    Hap.Medium -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                    Hap.Soft -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                    Hap.Select -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                    Hap.Success -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                }
                v.vibrate(e)
            } else {
                v.vibrate(VibrationEffect.createOneShot(if (k == Hap.Medium) 16 else 8, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }
}

fun Dp.coerce(min: Dp, max: Dp): Dp = if (this < min) min else if (this > max) max else this
@Suppress("unused") val TextUnit.asDpish get() = value.dp
