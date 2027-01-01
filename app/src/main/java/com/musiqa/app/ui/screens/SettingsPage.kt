package com.musiqa.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.musiqa.app.BuildConfig
import com.musiqa.app.data.ArtTheme
import com.musiqa.app.data.FontLib
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.PerfMode
import com.musiqa.app.data.Store
import com.musiqa.app.data.ThemeMode
import com.musiqa.app.data.Updater
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.Page
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.ACCENTS
import com.musiqa.app.ui.theme.Fonts
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.Haptics
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.Motion
import com.musiqa.app.ui.theme.T
import java.io.File
import java.util.Locale

private val COUNTRIES = listOf(
    "EG" to "مصر", "SA" to "السعودية", "AE" to "الإمارات", "KW" to "الكويت", "QA" to "قطر", "BH" to "البحرين", "OM" to "عُمان",
    "JO" to "الأردن", "LB" to "لبنان", "SY" to "سوريا", "IQ" to "العراق", "PS" to "فلسطين", "YE" to "اليمن", "SD" to "السودان",
    "LY" to "ليبيا", "TN" to "تونس", "DZ" to "الجزائر", "MA" to "المغرب", "US" to "أمريكا", "GB" to "بريطانيا", "FR" to "فرنسا", "DE" to "ألمانيا",
)

@Composable
private fun Group(title: String, foot: String? = null, content: @Composable () -> Unit) {
    val c = LocalColors.current
    val d = LocalDims.current
    Column(Modifier.fillMaxWidth().padding(horizontal = d.e).padding(top = 24.dp)) {
        Txt(title, T.footnote, c.text2, Modifier.padding(start = 16.dp, bottom = 6.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (c.dark) c.bg2 else c.bg2)) { content() }
        if (foot != null) Txt(foot, T.footnote, c.text2, Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp), maxLines = 8)
    }
}

@Composable
private fun Sep() {
    val c = LocalColors.current
    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(.5.dp).background(c.sep))
}

/** مفتاح تبديل أصلي (بلا Material)، هدف لمس 44. */
@Composable
private fun ToggleRow(label: String, on: Boolean, sub: String? = null, onChange: (Boolean) -> Unit) {
    val c = LocalColors.current
    val ctx = LocalContext.current
    val k by animateFloatAsState(if (on) 1f else 0f, Motion.soft(), label = "tg")
    val track by animateColorAsState(if (on) c.success else c.fill2, label = "tgc")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics { role = Role.Switch; stateDescription = if (on) "مفعّل" else "معطّل" }
            .press(label, 1f) { Haptics.fire(ctx, Hap.Light); onChange(!on) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Txt(label, T.body)
            if (sub != null) Txt(sub, T.footnote, c.text2, maxLines = 3)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(51.dp, 31.dp).clip(RoundedCornerShape(15.5.dp)).background(track).padding(2.dp)) {
            Box(
                Modifier.size(27.dp).graphicsLayer { translationX = -k * 20.dp.toPx() }
                    .shadow(2.dp, CircleShape).clip(CircleShape).background(Color.White),
            )
        }
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    Row(
        Modifier.fillMaxWidth().height(48.dp).press(label, 1f, Hap.Light, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, T.body, modifier = Modifier.weight(1f))
        if (selected) Ic(Icon.Check, c.accent, 20.dp, stroke = 2.4f)
    }
}

@Composable
private fun ActionRow(label: String, color: Color? = null, value: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalColors.current
    Row(
        Modifier.fillMaxWidth().height(48.dp).press(label, 1f, enabled = enabled, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, T.body, if (enabled) (color ?: c.accent) else c.text2, Modifier.weight(1f))
        if (value != null) Txt(value, T.body.copy(fontFamily = T.num.fontFamily), c.text2, maxLines = 1)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val c = LocalColors.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(label, T.body, modifier = Modifier.weight(1f))
        Txt(value, T.body.copy(fontFamily = T.num.fontFamily), c.text2, maxLines = 1)
    }
}

/** دوائر الألوان الثلاثة المستخرجة من الغلاف الحالي. */
@Composable
private fun ArtSwatches(colors: List<Int>) {
    val c = LocalColors.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(if (colors.isEmpty()) "شغّل أغنية لها غلاف" else "هوية الغلاف الحالي", T.body, c.text2, Modifier.weight(1f))
        colors.forEach { col ->
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(26.dp).clip(CircleShape).background(Color(col)).border(1.dp, c.sep, CircleShape))
        }
    }
}

/** صف خط في المكتبة: الاسم بخطه الفعلي بعد التنزيل، ثم تنزيل / استخدام / مستخدم. */
@Composable
private fun FontRow(item: FontLib.Item, installed: Boolean, busy: Boolean, inUse: Boolean, onUse: () -> Unit, onRemove: () -> Unit) {
    val c = LocalColors.current
    val ctx = LocalContext.current
    val fam: FontFamily? = remember(item.id, installed) { if (installed) Fonts.family(item.id) else null }
    val sample = if (item.arabic) "موسيقى تُطرب الروح 123" else "The quick brown fox 123"
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(item.name, if (fam != null) T.body.copy(fontFamily = fam) else T.body, maxLines = 1)
            Txt(if (fam != null) sample else item.style, if (fam != null) T.footnote.copy(fontFamily = fam) else T.footnote, c.text2, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        when {
            busy -> Txt("جارٍ التنزيل…", T.footnote, c.text2)
            inUse -> Ic(Icon.Check, c.accent, 20.dp, stroke = 2.4f)
            installed -> Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).press("حذف ${item.family}", .9f) { onRemove() }, contentAlignment = Alignment.Center) { Ic(Icon.Trash, c.text2, 18.dp) }
                Box(
                    Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(18.dp)).background(c.fill2)
                        .press("استخدام ${item.family}", .94f, Hap.Light) { onUse() }.padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt("استخدام", T.sub, c.accent) }
            }
            else -> Box(
                Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(18.dp)).background(c.fill2)
                    .press("تنزيل ${item.family}", .94f, Hap.Light) {
                        FontLib.download(item) { ok -> Ui.toast(if (ok) Icon.Check else Icon.X, if (ok) "نُزّل ${item.family}" else "تعذّر تنزيل الخط") }
                        Haptics.fire(ctx, Hap.Light)
                    }.padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) { Txt("تنزيل", T.sub, c.accent) }
        }
    }
}

private fun sizeLabel(b: Long): String? =
    if (b <= 0) null else String.format(Locale.US, "%.1f MB", b / 1_048_576.0)

private fun setFonts(ar: String? = null, la: String? = null) {
    Store.updateSettings { it.copy(fontAr = ar ?: it.fontAr, fontLa = la ?: it.fontLa) }
    val s = Store.settings.value
    Fonts.apply(s.fontAr, s.fontLa)
}

@Composable
fun SettingsPage() {
    val ctx = LocalContext.current
    val c = LocalColors.current
    val d = LocalDims.current
    val s by Store.settings.collectAsState()
    val hidden by Store.hidden.collectAsState()
    val lib by MediaRepo.lib.collectAsState()
    val up by Updater.state.collectAsState()
    val autoUp by Updater.auto.collectAsState()
    val art by ArtTheme.colors.collectAsState()
    val installed by FontLib.installed.collectAsState()
    val busy by FontLib.busy.collectAsState()
    var arOpen by remember { mutableStateOf(false) }
    var laOpen by remember { mutableStateOf(false) }
    Page("الإعدادات", null, back = true) {
        item("t", "lt") { Txt("الإعدادات", T.largeTitle, modifier = Modifier.padding(horizontal = d.e, vertical = 4.dp)) }
        item("g1", "g") {
            Group("المظهر") {
                ChoiceRow("داكن", s.theme == ThemeMode.Dark) { Store.updateSettings { it.copy(theme = ThemeMode.Dark) } }; Sep()
                ChoiceRow("فاتح", s.theme == ThemeMode.Light) { Store.updateSettings { it.copy(theme = ThemeMode.Light) } }; Sep()
                ChoiceRow("حسب النظام", s.theme == ThemeMode.System) { Store.updateSettings { it.copy(theme = ThemeMode.System) } }
            }
        }
        // ---------- الألوان ----------
        item("gc", "g") {
            Group(
                "الألوان",
                if (s.artTheme) "يأخذ التطبيق روح الغلاف: أرضيته تصبح جو التطبيق، ولونه المميز للأزرار، ولونه الثانوي للنصوص الفرعية — مع الحفاظ على وضوح القراءة."
                else "اختر لون التمييز للأزرار والعناصر النشطة.",
            ) {
                ToggleRow("هوية الغلاف", s.artTheme, "التطبيق يلبس شكل الأغنية التي تُشغَّل الآن.") { v -> Store.updateSettings { it.copy(artTheme = v) } }
                Sep()
                if (s.artTheme) {
                    ArtSwatches(art)
                } else {
                    LazyRow(
                        Modifier.padding(vertical = 10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item("def") {
                            val sel = s.accent == 0L
                            Box(
                                Modifier.size(44.dp).press("اللون الافتراضي", .9f, Hap.Light) { Store.updateSettings { it.copy(accent = 0L) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(32.dp).clip(CircleShape).background(Color(0xFFFA2D48)).border(if (sel) 3.dp else 0.dp, c.text, CircleShape))
                            }
                        }
                        items(ACCENTS, key = { it.second }) { (name, argb) ->
                            val sel = s.accent == argb
                            Box(
                                Modifier.size(44.dp).press(name, .9f, Hap.Light) { Store.updateSettings { it.copy(accent = argb) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(32.dp).clip(CircleShape).background(Color(argb.toInt())).border(if (sel) 3.dp else 0.dp, c.text, CircleShape))
                            }
                        }
                    }
                }
            }
        }
        // ---------- الخطوط ----------
        item("gf", "g") {
            Group("الخطوط", "خطوط مفتوحة الترخيص من Google Fonts. نزّل الخط مرة واحدة، ويعمل بعدها بلا اتصال.") {
                val ar = FontLib.find(s.fontAr)
                val la = FontLib.find(s.fontLa)
                InfoRow("الخط العربي", ar?.family ?: "IBM Plex Sans Arabic"); Sep()
                InfoRow("الخط اللاتيني والأرقام", la?.family ?: "Inter"); Sep()
                ActionRow(if (arOpen) "إخفاء مكتبة الخطوط العربية" else "مكتبة الخطوط العربية", value = "${FontLib.AR.size}") { arOpen = !arOpen }; Sep()
                ActionRow(if (laOpen) "إخفاء مكتبة الخطوط اللاتينية" else "مكتبة الخطوط اللاتينية", value = "${FontLib.LA.size}") { laOpen = !laOpen }
                if (s.fontAr.isNotEmpty() || s.fontLa.isNotEmpty()) {
                    Sep(); ActionRow("العودة إلى الخطوط الافتراضية", c.danger) { setFonts("", "") }
                }
            }
        }
        if (arOpen) {
            item("gfa-h", "g") { Txt("الخطوط العربية", T.footnote, c.text2, Modifier.padding(start = d.e + 16.dp, top = 16.dp, bottom = 6.dp)) }
            items(FontLib.AR, key = { "fa" + it.id }, contentType = { "font" }) { f ->
                Box(Modifier.padding(start = d.e, end = d.e, bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(c.bg2)) {
                    FontRow(
                        f, f.id in installed, f.id in busy, s.fontAr == f.id,
                        onUse = { setFonts(ar = f.id) },
                        onRemove = { if (s.fontAr == f.id) setFonts(ar = ""); FontLib.remove(f.id) },
                    )
                }
            }
        }
        if (laOpen) {
            item("gfl-h", "g") { Txt("الخطوط اللاتينية والأرقام", T.footnote, c.text2, Modifier.padding(start = d.e + 16.dp, top = 16.dp, bottom = 6.dp)) }
            items(FontLib.LA, key = { "fl" + it.id }, contentType = { "font" }) { f ->
                Box(Modifier.padding(start = d.e, end = d.e, bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(c.bg2)) {
                    FontRow(
                        f, f.id in installed, f.id in busy, s.fontLa == f.id,
                        onUse = { setFonts(la = f.id) },
                        onRemove = { if (s.fontLa == f.id) setFonts(la = ""); FontLib.remove(f.id) },
                    )
                }
            }
        }
        item("g2", "g") {
            Group("الأداء", "«متوازن» يموّه طبقتين فقط. «خفيف» يجعل كل الأسطح معتمة ويثبت الخلفيات، وهو الأنسب للأجهزة الضعيفة.") {
                ChoiceRow("عالٍ", s.perf == PerfMode.High) { Store.updateSettings { it.copy(perf = PerfMode.High, perfChosen = true) } }; Sep()
                ChoiceRow("متوازن", s.perf == PerfMode.Balanced) { Store.updateSettings { it.copy(perf = PerfMode.Balanced, perfChosen = true) } }; Sep()
                ChoiceRow("خفيف", s.perf == PerfMode.Lite) { Store.updateSettings { it.copy(perf = PerfMode.Lite, perfChosen = true) } }
            }
        }
        item("g3", "g") {
            Group("الإتاحة") {
                ToggleRow("تقليل الحركة", s.reduceMotion, "تتحول الانتقالات إلى تلاشٍ وتتوقف الخلفيات المتحركة.") { v -> Store.updateSettings { it.copy(reduceMotion = v) } }; Sep()
                ToggleRow("تقليل الشفافية", s.reduceTransparency) { v -> Store.updateSettings { it.copy(reduceTransparency = v) } }; Sep()
                ToggleRow("زيادة التباين", s.highContrast) { v -> Store.updateSettings { it.copy(highContrast = v) } }; Sep()
                ToggleRow("الاهتزاز", s.haptics) { v -> Store.updateSettings { it.copy(haptics = v) } }
            }
        }
        item("g4", "g") {
            Group("الكلمات", "تُجلب الكلمات المتزامنة من قاعدة LRCLIB المفتوحة، وتُحفظ على جهازك لتظهر بلا اتصال.") {
                ToggleRow("جلب الكلمات من الإنترنت", s.onlineLyrics) { v -> Store.updateSettings { it.copy(onlineLyrics = v) } }; Sep()
                ActionRow("حذف الكلمات المحفوظة", c.danger) {
                    Ui.confirm("حذف الكلمات المحفوظة؟", "ستُجلب من جديد عند الحاجة إذا كان الاتصال متاحًا.", "حذف") {
                        File(ctx.filesDir, "lyrics").deleteRecursively(); Ui.toast(Icon.Trash, "حُذفت الكلمات")
                    }
                }
            }
        }
        item("g5", "g") {
            Group("الراديو", "تظهر في «بث مباشر» محطات البلد المختار.") {
                LazyRow(Modifier.padding(vertical = 10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(COUNTRIES, key = { it.first }) { (code, name) ->
                        val sel = s.radioCountry == code
                        Box(
                            Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(if (sel) c.accent else c.fill2)
                                .press(name, .94f, Hap.Light) {
                                    Store.updateSettings { it.copy(radioCountry = code) }
                                    RadioData.local.value = null
                                }.padding(horizontal = 16.dp, vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) { Txt(name, T.sub, if (sel) Color.White else c.text) }
                    }
                }
            }
        }
        item("g6", "g") {
            Group("المكتبة", "يقرأ التطبيق الأغاني من جهازك فقط، ولا يعدّل ملفاتك أو يحذفها.") {
                ActionRow("إعادة فحص الجهاز", value = "${lib.songs.size}") { MediaRepo.rescan(ctx); Ui.toast(Icon.Refresh, "جارٍ الفحص") }; Sep()
                ActionRow("إظهار الألبومات المحذوفة من المكتبة", value = "${hidden.size}") { Store.unhideAll(); Ui.toast(Icon.Check, "ظهرت كل الألبومات") }; Sep()
                ActionRow("مسح سجل الاستماع", c.danger) {
                    Ui.confirm("مسح سجل الاستماع؟", "سيُمسح السجل المستخدم في «استمعت إليها مؤخرًا» والاقتراحات.", "مسح") {
                        Store.clearHistory(); Ui.toast(Icon.Trash, "مُسح السجل")
                    }
                }
            }
        }
        // ---------- التحديثات ----------
        item("g8", "g") {
            val foot: String = when (val u = up) {
                is Updater.St.Available -> u.r.notes.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
                    .take(6).joinToString("\n").ifBlank { "يتوفر الإصدار ${u.r.version}." }
                is Updater.St.Failed -> u.msg
                is Updater.St.UpToDate -> "أنت تستخدم أحدث إصدار (${BuildConfig.VERSION_NAME})."
                is Updater.St.Ready -> "إن لم تظهر شاشة التثبيت، اسمح لـ«موسيقى» بتثبيت التطبيقات ثم اضغط «تثبيت التحديث». بياناتك تبقى كما هي."
                else -> "يتحقق من آخر إصدار منشور لـ«موسيقى»، ويُثبَّت فوق النسخة الحالية دون أن تفقد مكتبتك أو إعداداتك."
            }
            Group("التحديثات", foot) {
                when (val u = up) {
                    is Updater.St.Checking -> ActionRow("جارٍ التحقق…", enabled = false) {}
                    is Updater.St.Available -> {
                        InfoRow("إصدار جديد متاح", u.r.version); Sep()
                        ActionRow("تنزيل وتثبيت", value = sizeLabel(u.r.sizeBytes)) { Updater.download(ctx, u.r) }
                    }
                    is Updater.St.Downloading -> ActionRow("جارٍ التنزيل…", value = "${u.pct}%", enabled = false) {}
                    is Updater.St.Ready -> ActionRow("تثبيت التحديث", value = u.r.version) { Updater.install(ctx, u.file) }
                    else -> ActionRow("التحقق من وجود تحديث") { Updater.check(ctx) }
                }
                Sep()
                ToggleRow("التحقق تلقائيًا", autoUp, "مرة يوميًا عند فتح التطبيق.") { v -> Updater.setAuto(v) }
            }
        }
        item("g7", "g") {
            Group("حول التطبيق") {
                InfoRow("الإصدار", BuildConfig.VERSION_NAME)
            }
        }
    }
    Haptics.enabled = s.haptics
}
