package com.musiqa.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.LangStations
import com.musiqa.app.data.Net
import com.musiqa.app.data.QuranRepo
import com.musiqa.app.data.RadioRepo
import com.musiqa.app.data.Station
import com.musiqa.app.data.Store
import com.musiqa.app.data.Track
import com.musiqa.app.player.Player
import com.musiqa.app.ui.Item
import com.musiqa.app.ui.Route
import com.musiqa.app.ui.SheetReq
import com.musiqa.app.ui.Tab
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.EmptyState
import com.musiqa.app.ui.components.HRow
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.LargeTitle
import com.musiqa.app.ui.components.LiveCard
import com.musiqa.app.ui.components.Page
import com.musiqa.app.ui.components.SectionHeader
import com.musiqa.app.ui.components.Skeleton
import com.musiqa.app.ui.components.SquareCard
import com.musiqa.app.ui.components.StationRow
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.WideCard
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.T
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** إذاعات القرآن المحمّلة مرة لكل جلسة. */
object QuranData {
    val all = MutableStateFlow<List<Station>?>(null)
    suspend fun load(ctx: android.content.Context) {
        if (!all.value.isNullOrEmpty()) return
        val a = QuranRepo.mp3quran(ctx)
        val b = QuranRepo.directory(ctx)
        all.value = a + b.filter { s -> a.none { it.name == s.name } }
    }
}

/**
 * تشغيل محطة داخل سياق القائمة اللي ظاهرة فيها، عشان السحب على المشغل
 * (أو التالي/السابق) يتنقل بين محطات نفس القائمة بالترتيب.
 */
private fun play(st: Station, list: List<Station> = listOf(st), ctxName: String = st.name) {
    val l = list.ifEmpty { listOf(st) }
    val i = l.indexOfFirst { it.uuid == st.uuid }
    if (i < 0) Player.playTrack(Track.of(st), ctxName)
    else Player.playList(l.map { Track.of(it) }, i, ctxName)
}

@Composable
private fun ChipBtn(label: String, onClick: () -> Unit) {
    val c = LocalColors.current
    Box(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.fill2)
            .press(label, .94f, Hap.Light, onClick = onClick).padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(label, T.sub) }
}

@Composable
fun RadioScreen() {
    val ctx = LocalContext.current
    val d = LocalDims.current
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    val local = RadioData.local.watch()
    val top = RadioData.top.watch()
    val arabic = RadioData.arabic.watch()
    val quran = QuranData.all.watch()
    val state = rememberLazyListState()
    var online by remember { mutableStateOf(true) }
    var talkLang by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { online = Net.online(ctx); launch { QuranData.load(ctx) }; RadioData.load(ctx) }

    val liveW = if (d.tablet) 360.dp else (d.width - d.e * 2 - 24.dp).coerceAtMost(330.dp)
    val liveH = liveW * (350f / 330f)
    val wide = if (d.tablet) 280.dp else 238.dp
    val sq = if (d.tablet) 160.dp else 140.dp

    Page("الراديو", Tab.Radio, state = state) {
        item("lt", "lt") { LargeTitle("الراديو", state) { Ui.push(Route.SettingsR) } }
        val nothing = local.isNullOrEmpty() && top.isNullOrEmpty() && arabic.isNullOrEmpty() && quran.isNullOrEmpty()
        if (nothing && (local != null || !online)) {
            item("off", "empty") {
                EmptyState(Icon.Globe, "لا يوجد اتصال", "الراديو يحتاج إلى الإنترنت. تأكد من الاتصال ثم حاول مجددًا.", "إعادة المحاولة") {
                    scope.launch { online = Net.online(ctx); QuranData.all.value = null; QuranData.load(ctx); RadioData.load(ctx, force = true) }
                }
            }
            return@Page
        }

        // ---------- القرآن الكريم ----------
        item("h-q", "sh") { SectionHeader("إذاعات القرآن الكريم", Modifier.padding(start = d.e, end = d.e, top = 8.dp, bottom = 12.dp), sub = "بث متواصل لكل قارئ") { Ui.push(Route.QuranR) } }
        item("q", "hrow") {
            val feat = quran?.let { QuranRepo.featured(it) }
            if (feat == null) Row(Modifier.padding(horizontal = d.e), horizontalArrangement = Arrangement.spacedBy(12.dp)) { repeat(3) { Skeleton(Modifier.size(sq), RoundedCornerShape(10.dp)) } }
            else {
                val featList = feat.map { it.second }
                HRow(feat, key = { it.second.uuid }) { (name, st) ->
                    SquareCard(name, "إذاعة مباشرة", Track.of(st).art, sq, Item.St(st), { play(st, featList, "إذاعات القرآن الكريم") }, Icon.Radio)
                }
            }
        }

        // ---------- بث مباشر ----------
        val live = (local.orEmpty().ifEmpty { arabic.orEmpty() }).take(10)
        item("h-live", "sh") { SectionHeader("بث مباشر", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) { Ui.push(Route.Stations("محطات بلدك", "__local")) } }
        item("live", "hrow") {
            if (live.isEmpty()) Row(Modifier.padding(horizontal = d.e)) { Skeleton(Modifier.size(liveW, liveH), RoundedCornerShape(12.dp)) }
            else HRow(live, key = { it.uuid }) { st -> LiveCard(st, liveW, liveH, { play(st, live, "بث مباشر") }) { Ui.sheet = SheetReq.StationInfo(st) } }
        }
        if (!top.isNullOrEmpty()) {
            item("h-top", "sh") { SectionHeader("أبرز المحطات", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp), sub = "الأكثر استماعًا في الدليل المفتوح") { Ui.push(Route.Stations("أبرز المحطات", "__top")) } }
            item("top", "hrow") { HRow(top, key = { it.uuid }) { st -> WideCard(st.name, st.country.ifBlank { st.tags.firstOrNull() ?: "" }, Track.of(st).art, wide, Item.St(st)) { play(st, top, "أبرز المحطات") } } }
        }

        // ---------- برامج وبودكاست: عربي / English ----------
        item("h-talk", "sh") { SectionHeader("برامج وبودكاست إذاعي", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 8.dp)) }
        item("talk-seg", "seg") {
            Row(Modifier.padding(horizontal = d.e).fillMaxWidth().height(32.dp).clip(RoundedCornerShape(9.dp)).background(c.fill3).padding(2.dp)) {
                listOf("عربي", "English").forEachIndexed { i, l ->
                    Box(
                        Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(7.dp)).background(if (talkLang == i) (if (c.dark) c.bg3 else Color.White) else Color.Transparent)
                            .press(l, .97f, Hap.Light) { talkLang = i },
                        contentAlignment = Alignment.Center,
                    ) { Txt(l, T.footnote.copy(fontWeight = if (talkLang == i) FontWeight.SemiBold else FontWeight.Medium)) }
                }
            }
        }
        item("talk-cats", "hrow") {
            val lang = if (talkLang == 0) "arabic" else "english"
            val cats = if (talkLang == 0) LangStations.ARABIC else LangStations.ENGLISH
            Box(Modifier.padding(top = 12.dp)) {
                HRow(cats, key = { lang + it.tag }) { cat -> ChipBtn(cat.title) { Ui.push(Route.Stations(cat.title, "__lang:$lang:${cat.tag}")) } }
            }
        }

        // ---------- حسب النوع ----------
        item("h-gen", "sh") { SectionHeader("محطات حسب النوع", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) }
        item("gen", "hrow") { HRow(RadioRepo.GENRES, key = { it.second }) { (name, tag) -> ChipBtn(name) { Ui.push(Route.Stations(name, tag)) } } }
        if (!arabic.isNullOrEmpty()) {
            item("h-ar", "sh") { SectionHeader("محطات عربية", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 4.dp)) { Ui.push(Route.Stations("محطات عربية", "__arabic")) } }
            items(arabic.take(6), key = { "ar" + it.uuid }, contentType = { "st" }) { st -> StationRow(st) { play(st, arabic, "محطات عربية") } }
        }
        item("note", "note") {
            Txt("المحطات من Radio Browser وإذاعات القرآن من mp3quran.net، وتُبث من مصادرها مباشرة.", T.footnote, c.text2, Modifier.padding(horizontal = d.e, vertical = 24.dp), maxLines = 3)
        }
        item("sp", "sp") { Spacer(Modifier.height(1.dp).width(1.dp)) }
    }
}

/** كل إذاعات القرآن الكريم، مع القرّاء المميّزين أولًا. */
@Composable
fun QuranPage() {
    val ctx = LocalContext.current
    val d = LocalDims.current
    val c = LocalColors.current
    val all = QuranData.all.watch()
    LaunchedEffect(Unit) { QuranData.load(ctx) }
    var q by remember { mutableStateOf("") }
    Page("القرآن الكريم", null, back = true) {
        item("t", "lt") { Txt("إذاعات القرآن الكريم", T.largeTitle, modifier = Modifier.padding(horizontal = d.e, vertical = 4.dp), maxLines = 2) }
        val l = all
        if (l == null) {
            items(8, contentType = { "sk" }) { Row(Modifier.padding(horizontal = d.e, vertical = 4.dp)) { Skeleton(Modifier.size(48.dp), RoundedCornerShape(6.dp)) } }
            return@Page
        }
        if (l.isEmpty()) {
            item("e", "empty") { EmptyState(Icon.Radio, "تعذّر التحميل", "تحقق من الاتصال ثم حاول مجددًا.") }
            return@Page
        }
        item("search", "search") {
            Box(Modifier.padding(horizontal = d.e, vertical = 8.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(c.fill3).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (q.isEmpty()) Txt("ابحث باسم القارئ", T.body, c.text3)
                androidx.compose.foundation.text.BasicTextField(q, { q = it.take(40) }, singleLine = true, textStyle = T.body.copy(color = c.text), cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent), modifier = Modifier.fillMaxWidth())
            }
        }
        val feat = QuranRepo.featured(l)
        val featList = feat.map { it.second }
        if (q.isBlank()) {
            item("h-f", "sh") { SectionHeader("قرّاء مختارون", Modifier.padding(start = d.e, end = d.e, top = 8.dp, bottom = 4.dp)) }
            items(feat, key = { "f" + it.second.uuid }, contentType = { "st" }) { (name, st) ->
                StationRow(st.copy(name = name, tags = listOf(st.name))) { play(st, featList, "قرّاء مختارون") }
            }
            item("h-a", "sh") { SectionHeader("كل الإذاعات (${l.size})", Modifier.padding(start = d.e, end = d.e, top = 24.dp, bottom = 4.dp)) }
        }
        val nq = com.musiqa.app.data.normalizeAr(q).replace(" ", "")
        val shown = if (nq.isEmpty()) l else l.filter { com.musiqa.app.data.normalizeAr(it.name).replace(" ", "").contains(nq) }
        items(shown, key = { it.uuid }, contentType = { "st" }) { st -> StationRow(st) { play(st, shown, "إذاعات القرآن الكريم") } }
    }
}

/** صفحة قائمة محطات (حسب النوع أو اللغة أو «عرض الكل»). */
@Composable
fun StationsPage(title: String, tag: String) {
    val ctx = LocalContext.current
    var list by remember(tag) { mutableStateOf<List<Station>?>(null) }
    LaunchedEffect(tag) {
        list = when {
            tag == "__local" -> RadioRepo.local(ctx, Store.settings.value.radioCountry, 80)
            tag == "__top" -> RadioRepo.top(ctx, 60)
            tag == "__arabic" -> RadioRepo.arabic(ctx, 80)
            tag == "__talk" -> RadioRepo.arabicTag(ctx, "news", 60)
            tag.startsWith("__lang:") -> {
                val p = tag.removePrefix("__lang:").split(':')
                LangStations.byLangTag(ctx, p.getOrElse(0) { "arabic" }, p.getOrElse(1) { "talk" }, 60)
            }
            else -> RadioRepo.byTag(ctx, tag, 60)
        }
    }
    Page(title, null, back = true) {
        item("t", "lt") { Txt(title, T.largeTitle, modifier = Modifier.padding(horizontal = LocalDims.current.e, vertical = 4.dp)) }
        val l = list
        when {
            l == null -> items(8, contentType = { "sk" }) {
                Row(Modifier.padding(horizontal = LocalDims.current.e, vertical = 4.dp)) { Skeleton(Modifier.size(48.dp), RoundedCornerShape(6.dp)) }
            }
            l.isEmpty() -> item("e", "empty") { EmptyState(Icon.Radio, "لا محطات", "لم نجد محطات متاحة الآن. تحقق من الاتصال أو جرّب فئة أخرى.") }
            else -> items(l, key = { it.uuid }, contentType = { "st" }) { st -> StationRow(st) { play(st, l, title) } }
        }
    }
}
