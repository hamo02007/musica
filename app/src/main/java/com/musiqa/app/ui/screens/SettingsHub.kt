package com.musiqa.app.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.musiqa.app.ui.DEFAULT_TABS
import com.musiqa.app.ui.GENERAL_SETTINGS_KEY
import com.musiqa.app.ui.GlassStyle
import com.musiqa.app.ui.Look
import com.musiqa.app.ui.LookStore
import com.musiqa.app.ui.Route
import com.musiqa.app.ui.Tab
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.Page
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.glass
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.T
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * جذر الإعدادات: هوية الترس + شريط التبويبات بمعاينة حيّة + الإيماءات + الزجاج والضبابية،
 * ومنها الدخول لبقية الإعدادات (المظهر والألوان والخطوط والتحديثات...) بدون تغيير فيها.
 */
@Composable
fun SettingsHub() {
    val c = LocalColors.current
    val d = LocalDims.current
    val look by LookStore.look.collectAsState()

    Page("الإعدادات", null, back = true) {
        item("hero", "hero") { HubHero() }

        item("g-gen", "group") {
            HubGroup(null) {
                HubNavRow(Icon.Gear, "عام", "المظهر والألوان والخطوط والتحديثات وغيرها") {
                    Ui.push(Route.SeeAll(GENERAL_SETTINGS_KEY, "الإعدادات العامة"))
                }
            }
        }

        // ---------- شريط التبويبات ----------
        item("g-tabs", "group") {
            HubGroup("شريط التبويبات", "اختار من 3 لـ 5 تبويبات ورتّبهم. المعاينة بتتغير فورًا، والشريط الحقيقي كمان.") {
                Box(Modifier.padding(12.dp)) { HubBarPreview(look) }
                HubSep()
                val hidden = DEFAULT_TABS.filter { it !in look.tabs }
                (look.tabs + hidden).forEachIndexed { i, t ->
                    val on = t in look.tabs
                    val idx = look.tabs.indexOf(t)
                    HubTabRow(
                        tab = t, on = on,
                        canUp = on && idx > 0, canDown = on && idx in 0 until look.tabs.lastIndex,
                        onToggle = {
                            if (on) {
                                if (look.tabs.size <= 3) Ui.toast(Icon.X, "لازم 3 تبويبات على الأقل")
                                else LookStore.update { it.copy(tabs = it.tabs - t) }
                            } else LookStore.update { it.copy(tabs = it.tabs + t) }
                        },
                        onUp = { LookStore.update { it.copy(tabs = it.tabs.toMutableList().apply { add(idx - 1, removeAt(idx)) }) } },
                        onDown = { LookStore.update { it.copy(tabs = it.tabs.toMutableList().apply { add(idx + 1, removeAt(idx)) }) } },
                    )
                    if (i < DEFAULT_TABS.lastIndex) HubSep(56.dp)
                }
                HubSep()
                HubToggle("أسماء التبويبات", "إظهار الاسم تحت كل أيقونة", look.labels) { v -> LookStore.update { it.copy(labels = v) } }
            }
        }

        // ---------- الإيماءات ----------
        item("g-gest", "group") {
            HubGroup("الإيماءات", "السحب بيحرّك الصفحة أو الغلاف مع صباعك فعلًا، ولو سبته قبل النص بيرجع مكانه.") {
                HubToggle("السحب بين التبويبات", "اسحب يمين وشمال على أي صفحة رئيسية", look.swipeTabs) { v -> LookStore.update { it.copy(swipeTabs = v) } }
                HubSep(16.dp)
                HubToggle("السحب بين الأغاني والمحطات", "اسحب على المشغل المصغّر للتالي أو السابق", look.swipeTracks) { v -> LookStore.update { it.copy(swipeTracks = v) } }
            }
        }

        // ---------- الزجاج والضبابية ----------
        item("g-glass", "group") {
            HubGroup(
                "الزجاج والضبابية",
                "الضبابية الحقيقية بتشتغل على Android 12 أو أحدث، وبتقف تلقائيًا في وضع الأداء الخفيف أو مع تقليل الشفافية.",
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Txt("نمط الأسطح العائمة", T.body)
                    Spacer(Modifier.height(10.dp))
                    HubSeg(GlassStyle.entries.map { it.title }, look.glass.ordinal) { i -> LookStore.update { it.copy(glass = GlassStyle.entries[i]) } }
                }
                HubSep(16.dp)
                HubToggle("ضبابية حقيقية", "تمويه حي للمحتوى اللي ورا الشريط والمشغل", look.realBlur, enabled = look.glass != GlassStyle.Solid) { v ->
                    LookStore.update { it.copy(realBlur = v) }
                }
                if (look.realBlur && look.glass != GlassStyle.Solid) {
                    HubSep(16.dp)
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Txt("قوة الضبابية", T.body)
                        Spacer(Modifier.height(10.dp))
                        HubSeg(listOf("خفيفة", "متوسطة", "قوية"), look.blurLevel) { i -> LookStore.update { it.copy(blurLevel = i) } }
                    }
                }
            }
        }

        item("g-reset", "group") {
            HubGroup(null) {
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .press("استرجاع الافتراضي", .98f) {
                            Ui.confirm("استرجاع الافتراضي؟", "هيرجع الشريط والإيماءات والزجاج لإعداداتهم الأصلية.", "استرجاع") { LookStore.reset() }
                        }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { Txt("استرجاع إعدادات الشريط والزجاج", T.body, c.accent) }
            }
        }
        item("bottom", "sp") { Spacer(Modifier.height(d.safeBottom + 150.dp)) }
    }
}

// ================= المكوّنات =================

/** رأس الإعدادات: ترس بلون التمييز داخل قرص زجاجي. */
@Composable
private fun HubHero() {
    val c = LocalColors.current
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(88.dp)
                .glass(RoundedCornerShape(26.dp), c.accent.copy(alpha = .16f), live = false, elevation = 10.dp),
            contentAlignment = Alignment.Center,
        ) { CogGlyph(52.dp, c.accent) }
        Spacer(Modifier.height(12.dp))
        Txt("الإعدادات", T.largeTitle, align = TextAlign.Center)
        Txt("خصّص شكل موسيقى وإحساسها", T.footnote, c.text2, align = TextAlign.Center)
    }
}

/** ترس حقيقي بأسنان (8 أسنان) مرسوم بالخطوط، متماشي مع عائلة الأيقونات. */
@Composable
fun CogGlyph(size: Dp, color: Color, stroke: Float = 2f) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val cx = this.size.width / 2; val cy = this.size.height / 2
        val path = Path()
        val n = 8
        var first = true
        for (i in 0 until n) {
            val a = 2 * PI * i / n
            listOf(-.2 to 7.6f, -.13 to 9.8f, .13 to 9.8f, .2 to 7.6f).forEach { (da, r) ->
                val x = cx + (r * s) * cos(a + da).toFloat()
                val y = cy + (r * s) * sin(a + da).toFloat()
                if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
            }
        }
        path.close()
        val st = Stroke(width = stroke * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(path, color, style = st)
        drawCircle(color, radius = 3.2f * s, center = Offset(cx, cy), style = st)
    }
}

@Composable
private fun HubGroup(title: String?, footer: String? = null, content: @Composable () -> Unit) {
    val c = LocalColors.current
    val d = LocalDims.current
    Column(Modifier.fillMaxWidth().padding(horizontal = d.e).padding(bottom = 26.dp)) {
        if (title != null) Txt(title, T.footnote.copy(fontWeight = FontWeight.SemiBold), c.text2, modifier = Modifier.padding(start = 16.dp, bottom = 7.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.bg2)) { content() }
        if (footer != null) Txt(footer, T.footnote, c.text2, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 7.dp))
    }
}

@Composable
private fun HubSep(start: Dp = 0.dp) {
    val c = LocalColors.current
    Box(Modifier.fillMaxWidth().padding(start = start).height(.5.dp).background(c.sep))
}

@Composable
private fun HubNavRow(icon: Icon, title: String, sub: String, onClick: () -> Unit) {
    val c = LocalColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).press(title, .98f, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(c.accent), contentAlignment = Alignment.Center) { CogGlyph(20.dp, c.bg, 2.4f) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Txt(title, T.body)
            Txt(sub, T.footnote, c.text2)
        }
        Ic(Icon.Chev, c.text3, 16.dp, stroke = 2.4f)
    }
}

@Composable
private fun HubToggle(title: String, sub: String?, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val c = LocalColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .press("$title: ${if (on) "مفعّل" else "متوقف"}", .99f, Hap.Light, enabled = enabled) { onChange(!on) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Txt(title, T.body, if (enabled) c.text else c.text3)
            if (sub != null) Txt(sub, T.footnote, c.text2)
        }
        Spacer(Modifier.width(12.dp))
        HubSwitch(on && enabled)
    }
}

/** مفتاح بأسلوب iOS: الإبهام يتحرك بنابض والمسار يتلوّن بلون التمييز. */
@Composable
private fun HubSwitch(on: Boolean) {
    val c = LocalColors.current
    val p by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = .72f, stiffness = Spring.StiffnessMedium), label = "sw")
    Box(
        Modifier.size(51.dp, 31.dp).clip(CircleShape).background(lerp(c.fill2, c.accent, p)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.offset { IntOffset((2.dp.toPx() + p * 20.dp.toPx()).roundToInt(), 0) }
                .size(27.dp).shadow(3.dp, CircleShape).background(Color.White, CircleShape),
        )
    }
}

/** تحكم مقسّم بأسلوب iOS. */
@Composable
private fun HubSeg(options: List<String>, sel: Int, onSel: (Int) -> Unit) {
    val c = LocalColors.current
    Row(
        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(11.dp)).background(c.fill2).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { i, s ->
            val on = i == sel
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .then(if (on) Modifier.shadow(2.dp, RoundedCornerShape(8.dp)) else Modifier)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (on) c.bg else Color.Transparent)
                    .press(s, .96f, Hap.Select) { onSel(i) },
                contentAlignment = Alignment.Center,
            ) { Txt(s, if (on) T.sub.copy(fontWeight = FontWeight.SemiBold) else T.sub, if (on) c.text else c.text2, align = TextAlign.Center) }
        }
    }
}

@Composable
private fun HubTabRow(tab: Tab, on: Boolean, canUp: Boolean, canDown: Boolean, onToggle: () -> Unit, onUp: () -> Unit, onDown: () -> Unit) {
    val c = LocalColors.current
    Row(Modifier.fillMaxWidth().height(52.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).press(if (on) "إخفاء ${tab.title}" else "إظهار ${tab.title}", .9f, Hap.Light, onClick = onToggle), contentAlignment = Alignment.Center) {
            HubCheck(on)
        }
        Ic(if (on) tab.iconF else tab.icon, if (on) c.accent else c.text3, 22.dp)
        Spacer(Modifier.width(12.dp))
        Txt(tab.title, T.body, if (on) c.text else c.text2, modifier = Modifier.weight(1f))
        if (on) {
            Box(Modifier.size(44.dp).press("تحريك ${tab.title} لأعلى", .9f, Hap.Select, enabled = canUp, onClick = onUp), contentAlignment = Alignment.Center) {
                Ic(Icon.Up, if (canUp) c.accent else c.text3, 18.dp, stroke = 2.2f)
            }
            Box(Modifier.size(44.dp).press("تحريك ${tab.title} لأسفل", .9f, Hap.Select, enabled = canDown, onClick = onDown), contentAlignment = Alignment.Center) {
                Ic(Icon.Down, if (canDown) c.accent else c.text3, 18.dp, stroke = 2.2f)
            }
        }
    }
}

@Composable
private fun HubCheck(on: Boolean) {
    val c = LocalColors.current
    Canvas(Modifier.size(24.dp)) {
        val r = size.minDimension / 2
        if (on) {
            drawCircle(c.accent, r)
            val p = Path().apply {
                moveTo(size.width * .28f, size.height * .52f)
                lineTo(size.width * .44f, size.height * .67f)
                lineTo(size.width * .73f, size.height * .36f)
            }
            drawPath(p, c.bg, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else drawCircle(c.text3, r - 1.dp.toPx(), style = Stroke(width = 1.5.dp.toPx()))
    }
}

/** معاينة حيّة للشريط فوق خلفية ملوّنة عشان يبان شكل الزجاج المختار. */
@Composable
private fun HubBarPreview(look: Look) {
    val c = LocalColors.current
    Box(
        Modifier.fillMaxWidth().height(124.dp).clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(c.accent, c.accent.copy(alpha = .45f), c.bg))),
        contentAlignment = Alignment.Center,
    ) {
        // أشكال خلفية بسيطة تحت الشريط
        Box(Modifier.align(Alignment.TopStart).offset(18.dp, 14.dp).size(70.dp, 70.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = .22f)))
        Box(Modifier.align(Alignment.BottomEnd).offset((-24).dp, (-10).dp).size(90.dp, 44.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = .18f)))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(62.dp)
                .glass(RoundedCornerShape(31.dp), c.tabFill, live = false, elevation = 8.dp)
                .padding(4.dp),
        ) {
            look.tabs.forEachIndexed { i, t ->
                val on = i == 0
                Column(
                    Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(27.dp)).background(if (on) c.pillSel else Color.Transparent),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val tint = if (on) c.accent else c.text
                    Ic(if (on) t.iconF else t.icon, tint, if (look.labels) 22.dp else 25.dp, stroke = if (on) 2.3f else 1.9f)
                    if (look.labels) Txt(t.title, if (on) T.tab.copy(fontWeight = FontWeight.SemiBold) else T.tab, tint, align = TextAlign.Center)
                }
            }
        }
    }
}
