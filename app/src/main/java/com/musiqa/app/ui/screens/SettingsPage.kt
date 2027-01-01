package com.musiqa.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.musiqa.app.BuildConfig
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.PerfMode
import com.musiqa.app.data.Spotify
import com.musiqa.app.data.SpotifyAuth
import com.musiqa.app.data.Store
import com.musiqa.app.data.ThemeMode
import com.musiqa.app.data.Updater
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.Page
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.press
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

/** حقل نصي بسيط داخل مجموعة الإعدادات (اتجاه LTR للمعرّفات). */
@Composable
private fun FieldRow(label: String, value: String, hint: String, onChange: (String) -> Unit) {
    val c = LocalColors.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(label, T.body, modifier = Modifier.width(88.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(Modifier.weight(1f).padding(vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Txt(hint, T.body, c.text2, maxLines = 1)
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = T.body.copy(color = c.text, fontFamily = T.num.fontFamily),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** صف بعنوان وسطر ثانٍ، يفتح رابطًا في Spotify. */
@Composable
private fun LinkRow(title: String, sub: String, onClick: () -> Unit) {
    val c = LocalColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).press(title, 1f, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Txt(title, T.body, maxLines = 1)
            if (sub.isNotBlank()) Txt(sub, T.footnote, c.text2, maxLines = 1)
        }
    }
}

private fun sizeLabel(b: Long): String? =
    if (b <= 0) null else String.format(Locale.US, "%.1f MB", b / 1_048_576.0)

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
    val sp by SpotifyAuth.state.collectAsState()
    Page("الإعدادات", null, back = true) {
        item("t", "lt") { Txt("الإعدادات", T.largeTitle, modifier = Modifier.padding(horizontal = d.e, vertical = 4.dp)) }
        item("g1", "g") {
            Group("المظهر") {
                ChoiceRow("داكن", s.theme == ThemeMode.Dark) { Store.updateSettings { it.copy(theme = ThemeMode.Dark) } }; Sep()
                ChoiceRow("فاتح", s.theme == ThemeMode.Light) { Store.updateSettings { it.copy(theme = ThemeMode.Light) } }; Sep()
                ChoiceRow("حسب النظام", s.theme == ThemeMode.System) { Store.updateSettings { it.copy(theme = ThemeMode.System) } }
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
        // ---------- Spotify (ميزة اختيارية) ----------
        item("g9", "g") {
            val clip = LocalClipboardManager.current
            val foot = if (!sp.enabled) {
                "ميزة اختيارية. ما دامت متوقفة لا يتصل التطبيق بحساب Spotify، وتبقى روابط Spotify والبودكاست تعمل كما هي."
            } else if (!sp.loggedIn) {
                "أنشئ تطبيقًا في لوحة Spotify for Developers، وأضف رابط الرجوع المنسوخ في Redirect URIs، ثم الصق Client ID هنا. في وضع التطوير يعمل التسجيل لحسابك وللحسابات المضافة في Users Management فقط."
            } else {
                "الضغط على أي عنصر يفتحه في تطبيق Spotify."
            }
            Group("Spotify", foot) {
                ToggleRow("تسجيل الدخول بحساب Spotify", sp.enabled) { v -> SpotifyAuth.setEnabled(v) }
                if (sp.enabled) {
                    Sep()
                    if (!sp.loggedIn) {
                        FieldRow("Client ID", sp.clientId, "الصق هنا") { SpotifyAuth.setClientId(it) }; Sep()
                        ActionRow("نسخ رابط الرجوع", value = SpotifyAuth.REDIRECT) {
                            clip.setText(AnnotatedString(SpotifyAuth.REDIRECT)); Ui.toast(Icon.Check, "نُسخ الرابط")
                        }; Sep()
                        ActionRow(if (sp.busy) "جارٍ تسجيل الدخول…" else "تسجيل الدخول", enabled = !sp.busy && sp.clientId.isNotBlank()) {
                            SpotifyAuth.login(ctx)
                        }
                    } else {
                        InfoRow(sp.profile?.name ?: "حساب Spotify", if (sp.profile?.product == "premium") "Premium" else (sp.profile?.product ?: "")); Sep()
                        ActionRow(if (sp.busy) "جارٍ التحديث…" else "تحديث البيانات", enabled = !sp.busy) { SpotifyAuth.refresh() }; Sep()
                        ActionRow("تسجيل الخروج", c.danger) {
                            Ui.confirm("تسجيل الخروج من Spotify؟", "سيُحذف رمز الدخول من هذا الجهاز فقط.", "خروج") { SpotifyAuth.logout() }
                        }
                    }
                    sp.error?.let { e -> Sep(); Txt(e, T.footnote, c.danger, Modifier.padding(16.dp), maxLines = 5) }
                }
            }
        }
        if (sp.enabled && sp.loggedIn && sp.playlists.isNotEmpty()) {
            item("g10", "g") {
                Group("قوائمي على Spotify") {
                    sp.playlists.forEachIndexed { i, p ->
                        if (i > 0) Sep()
                        LinkRow(p.title, p.sub) { Spotify.open(ctx, p.url) }
                    }
                }
            }
        }
        if (sp.enabled && sp.loggedIn && sp.recent.isNotEmpty()) {
            item("g11", "g") {
                Group("شغّلته مؤخرًا على Spotify") {
                    sp.recent.forEachIndexed { i, t ->
                        if (i > 0) Sep()
                        LinkRow(t.title, t.sub) { Spotify.open(ctx, t.url) }
                    }
                }
            }
        }
        item("g7", "g") {
            Group("حول التطبيق") {
                Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Txt("الإصدار", T.body, modifier = Modifier.weight(1f)); Txt(BuildConfig.VERSION_NAME, T.body.copy(fontFamily = T.num.fontFamily), c.text2)
                }
                Sep()
                Txt(
                    "الراديو: دليل Radio Browser المفتوح.\nالكلمات: قاعدة LRCLIB المفتوحة.\nالموسيقى: ملفاتك على الجهاز.",
                    T.footnote, c.text2, Modifier.padding(16.dp), maxLines = 6,
                )
            }
        }
    }
    Haptics.enabled = s.haptics
}
