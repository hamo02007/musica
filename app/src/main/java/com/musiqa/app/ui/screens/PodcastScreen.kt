package com.musiqa.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.ArtRef
import com.musiqa.app.data.Episode
import com.musiqa.app.data.PodStore
import com.musiqa.app.data.PodcastRepo
import com.musiqa.app.data.Show
import com.musiqa.app.data.Spotify
import com.musiqa.app.data.fmtTime
import com.musiqa.app.data.track
import com.musiqa.app.player.Player
import com.musiqa.app.ui.Route
import com.musiqa.app.ui.Tab
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.ArtImage
import com.musiqa.app.ui.components.EmptyState
import com.musiqa.app.ui.components.HRow
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.LargeTitle
import com.musiqa.app.ui.components.Page
import com.musiqa.app.ui.components.R10
import com.musiqa.app.ui.components.R12
import com.musiqa.app.ui.components.SectionHeader
import com.musiqa.app.ui.components.Skeleton
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.currentKey
import com.musiqa.app.ui.components.isPlaying
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.T
import java.util.Calendar

private val MONTHS = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")

/** تاريخ عربي بأرقام 0-9. */
fun arDate(ms: Long): String {
    if (ms <= 0) return ""
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    val now = Calendar.getInstance()
    val sameYear = c.get(Calendar.YEAR) == now.get(Calendar.YEAR)
    return "${c.get(Calendar.DAY_OF_MONTH)} ${MONTHS[c.get(Calendar.MONTH)]}" + if (sameYear) "" else " ${c.get(Calendar.YEAR)}"
}

fun Show.art(): ArtRef = if (art.isNotBlank()) ArtRef.Url(art, title.hashCode() and 0xffff) else ArtRef.Gen(title.hashCode() and 0xffff)
fun Show.route() = Route.ShowR(id, title, author, art, feed)
fun Route.ShowR.show() = Show(id, title, author, art, feed)

fun playEpisode(e: Episode) {
    PodStore.notePlaying(e)
    if (currentKeyNow() == e.key) Player.toggle() else Player.playTrack(e.track(), e.show)
}

private fun currentKeyNow() = Player.state.value.current?.key

/** شريط تحكم الحلقة: −15 · تشغيل · +30 · السرعة · مؤقت النوم. */
@Composable
fun PodControls(modifier: Modifier = Modifier) {
    val c = LocalColors.current
    val ps by Player.state.collectAsState()
    val sleep by PodStore.sleepAt.collectAsState()
    val t = ps.current ?: return
    if (!t.key.startsWith("ep:")) return
    val speeds = listOf(1f, 1.25f, 1.5f, 1.75f, 2f, .75f)
    val sleeps = listOf(0, 15, 30, 45, 60, -1)
    var sleepIdx by remember { mutableIntStateOf(0) }
    Column(modifier.fillMaxWidth().clip(R12).background(c.bg2).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArtImage(t.art, Modifier.size(44.dp), RoundedCornerShape(8.dp), 96.dp, Icon.Mic)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Txt(t.title, T.sub, maxLines = 1)
                Txt(t.artist, T.footnote, c.text2)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            TextCircle("15-", "رجوع 15 ثانية") { Player.skipBy(-15_000) }
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(c.accent).press(if (ps.playing) "إيقاف مؤقت" else "تشغيل", .9f, Hap.Soft) { Player.toggle() },
                contentAlignment = Alignment.Center,
            ) { Ic(if (ps.playing) Icon.Pause else Icon.Play, Color.White, 24.dp) }
            TextCircle("30+", "تقديم 30 ثانية") { Player.skipBy(30_000) }
            Chip(fmtSpeed(ps.speed), "سرعة التشغيل") {
                val i = speeds.indexOfFirst { kotlin.math.abs(it - ps.speed) < .01f }
                PodStore.setSpeed(speeds[(i + 1) % speeds.size])
            }
            Chip(
                when { sleep == 0L -> "مؤقت"; sleep == -1L -> "نهاية الحلقة"; else -> "${((sleep - System.currentTimeMillis()) / 60000 + 1).coerceAtLeast(1)} د" },
                "مؤقت النوم",
            ) {
                sleepIdx = (sleepIdx + 1) % sleeps.size
                PodStore.setSleep(sleeps[sleepIdx])
                Ui.toast(Icon.Clock, when (val m = sleeps[sleepIdx]) { 0 -> "أُلغي مؤقت النوم"; -1 -> "يتوقف في نهاية الحلقة"; else -> "يتوقف بعد $m دقيقة" })
            }
        }
    }
}

private fun fmtSpeed(f: Float): String {
    val s = if (f % 1f == 0f) f.toInt().toString() else f.toString().trimEnd('0')
    return "$s×"
}

@Composable
private fun TextCircle(t: String, label: String, onClick: () -> Unit) {
    val c = LocalColors.current
    Box(Modifier.size(44.dp).clip(CircleShape).background(c.fill2).press(label, .9f, Hap.Light, onClick = onClick), contentAlignment = Alignment.Center) {
        Txt(t, T.caption1.copy(fontFamily = T.num.fontFamily, fontWeight = FontWeight.Bold), c.text)
    }
}

@Composable
private fun Chip(t: String, label: String, onClick: () -> Unit) {
    val c = LocalColors.current
    Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.fill2).press(label, .94f, Hap.Light, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        Txt(t, T.footnote.copy(fontWeight = FontWeight.SemiBold), c.text)
    }
}

/** صف حلقة: التاريخ والمدة، والعنوان والوصف، وشريط التقدم، وأزرار التشغيل والتالي والعلامة والمشاركة. */
@Composable
fun EpisodeRow(e: Episode, showName: Boolean = false) {
    val c = LocalColors.current
    val d = LocalDims.current
    val ctx = LocalContext.current
    val prog by PodStore.progress.collectAsState()
    val played by PodStore.played.collectAsState()
    val cur = currentKey() == e.key
    val playing = isPlaying() && cur
    val pos = prog[e.key] ?: 0L
    val done = e.key in played
    Column(Modifier.fillMaxWidth().padding(horizontal = d.e, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showName) {
                ArtImage(if (e.art.isNotBlank()) ArtRef.Url(e.art, e.show.hashCode()) else ArtRef.Gen(e.show.hashCode()), Modifier.size(40.dp), RoundedCornerShape(6.dp), 96.dp, Icon.Mic)
                Spacer(Modifier.width(10.dp))
            }
            Txt(listOf(if (showName) e.show else "", arDate(e.date)).filter { it.isNotBlank() }.joinToString(" · "), T.caption1, c.text2)
        }
        Spacer(Modifier.height(4.dp))
        Txt(e.title, T.headline, if (cur) c.accent else c.text, maxLines = 2)
        if (e.desc.isNotBlank()) Txt(e.desc, T.footnote, c.text2, maxLines = 2)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(c.fill2).press(if (playing) "إيقاف مؤقت" else "تشغيل الحلقة", .9f, Hap.Soft) { playEpisode(e) },
                contentAlignment = Alignment.Center,
            ) { Ic(if (playing) Icon.Pause else Icon.Play, c.accent, 16.dp) }
            Spacer(Modifier.width(8.dp))
            val remain = when {
                done -> "مسموعة"
                pos > 0 && e.durationMs > 0 -> "متبقٍ ${fmtTime(e.durationMs - pos)}"
                e.durationMs > 0 -> fmtTime(e.durationMs)
                else -> ""
            }
            Column(Modifier.weight(1f)) {
                Txt(remain, T.caption1, if (done) c.success else c.text2)
                if (pos > 0 && e.durationMs > 0 && !done) {
                    Spacer(Modifier.height(3.dp))
                    Box(Modifier.width(80.dp).height(3.dp).clip(RoundedCornerShape(1.5.dp)).background(c.fill2)) {
                        Box(Modifier.width(80.dp * (pos.toFloat() / e.durationMs).coerceIn(0f, 1f)).height(3.dp).background(c.accent))
                    }
                }
            }
            Box(Modifier.size(44.dp).press("تشغيل التالي", .9f, Hap.Light) { Player.playNext(listOf(e.track())); PodStore.notePlaying(e); Ui.toast(Icon.PNext, "ستُشغّل بعد الحالية") }, contentAlignment = Alignment.Center) { Ic(Icon.PNext, c.text2, 20.dp) }
            Box(Modifier.size(44.dp).press(if (done) "إلغاء علامة مسموعة" else "وضع علامة مسموعة", .9f, Hap.Light) { PodStore.markPlayed(e.key, !done) }, contentAlignment = Alignment.Center) { Ic(Icon.Check, if (done) c.success else c.text2, 20.dp) }
            Box(Modifier.size(44.dp).press("مشاركة", .9f) { Ui.shareText(ctx, e.title + "\n" + e.show + "\n" + e.url) }, contentAlignment = Alignment.Center) { Ic(Icon.Share, c.text2, 20.dp) }
        }
    }
    Box(Modifier.fillMaxWidth().padding(start = d.e).height(.5.dp).background(c.sep))
}

@Composable
private fun ShowSquare(s: Show, size: Dp) {
    val c = LocalColors.current
    Column(Modifier.width(size)) {
        ArtImage(s.art(), Modifier.size(size).press(s.title) { Ui.push(s.route()) }, R10, size, Icon.Mic)
        Spacer(Modifier.height(6.dp))
        Txt(s.title, T.sub, maxLines = 2)
        Txt(s.author, T.footnote, c.text2)
    }
}

@Composable
fun PodcastScreen() {
    val ctx = LocalContext.current
    val c = LocalColors.current
    val d = LocalDims.current
    val kb = LocalSoftwareKeyboardController.current
    val state = rememberLazyListState()
    LaunchedEffect(Unit) { PodStore.ensure(ctx) }
    val follows by PodStore.follows.collectAsState()
    val recent by PodStore.recent.collectAsState()
    val played by PodStore.played.collectAsState()
    val links by PodStore.links.collectAsState()
    var lang by remember { mutableIntStateOf(0) }
    val country = if (lang == 0) "eg" else "us"
    var top by remember(country) { mutableStateOf<List<Show>?>(null) }
    LaunchedEffect(country) { top = PodcastRepo.top(ctx, country, 25) }
    var fresh by remember { mutableStateOf<List<Episode>>(emptyList()) }
    LaunchedEffect(follows) {
        fresh = follows.take(8).flatMap { PodcastRepo.episodes(ctx, it).second.take(3) }.sortedByDescending { it.date }.take(15)
    }
    var q by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    val sq = if (d.tablet) 170.dp else 140.dp

    Page("بودكاست", Tab.Podcast, state = state) {
        item("lt", "lt") { LargeTitle("بودكاست", state) { Ui.push(Route.SettingsR) } }
        item("ctl", "ctl") { PodControls(Modifier.padding(horizontal = d.e, vertical = 8.dp)) }
        item("search", "search") {
            Row(
                Modifier.padding(horizontal = d.e, vertical = 8.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(c.fill3).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Ic(Icon.Search, c.text2, 18.dp)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (q.isEmpty()) Txt("ابحث عن برنامج", T.body, c.text3)
                    BasicTextField(
                        q, { q = it.take(60) }, singleLine = true, textStyle = T.body.copy(color = c.text), cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { if (q.isNotBlank()) { kb?.hide(); Ui.push(Route.PodList("نتائج «${q.trim()}»", q.trim(), country)) } }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        val cont = recent.filter { it.key !in played }.take(12)
        if (cont.isNotEmpty()) {
            item("h-cont", "sh") { SectionHeader("تابع الاستماع", Modifier.padding(start = d.e, end = d.e, top = 16.dp, bottom = 8.dp)) }
            item("cont", "hrow") {
                HRow(cont, key = { it.key }) { e ->
                    Column(Modifier.width(if (d.tablet) 300.dp else 250.dp).clip(R12).background(c.bg2).press(e.title, .97f) { playEpisode(e) }.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArtImage(if (e.art.isNotBlank()) ArtRef.Url(e.art, e.show.hashCode()) else ArtRef.Gen(e.show.hashCode()), Modifier.size(56.dp), RoundedCornerShape(8.dp), 96.dp, Icon.Mic)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Txt(e.show, T.caption1, c.text2)
                                Txt(e.title, T.sub, maxLines = 2)
                            }
                        }
                    }
                }
            }
        }
        if (follows.isNotEmpty()) {
            item("h-fol", "sh") { SectionHeader("برامجك", Modifier.padding(start = d.e, end = d.e, top = 24.dp, bottom = 12.dp)) }
            item("fol", "hrow") { HRow(follows, key = { it.id }) { s -> ShowSquare(s, sq) } }
        }
        if (fresh.isNotEmpty()) {
            item("h-new", "sh") { SectionHeader("جديد من برامجك", Modifier.padding(start = d.e, end = d.e, top = 24.dp, bottom = 4.dp)) }
            items(fresh, key = { "f" + it.key }, contentType = { "ep" }) { e -> EpisodeRow(e, showName = true) }
        }

        // ---------- Spotify ----------
        item("h-sp", "sh") { SectionHeader("سبوتيفاي", Modifier.padding(start = d.e, end = d.e, top = 24.dp, bottom = 4.dp), sub = "الصق رابط أغنية أو ألبوم أو بودكاست ليفتح في تطبيق Spotify") }
        item("sp-add", "spadd") {
            Row(Modifier.padding(horizontal = d.e, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp)).background(c.fill3).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (link.isEmpty()) Txt("https://open.spotify.com/…", T.body, c.text3)
                    BasicTextField(link, { link = it.trim() }, singleLine = true, textStyle = T.body.copy(color = c.text), cursorBrush = SolidColor(c.accent), modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.height(44.dp).clip(RoundedCornerShape(10.dp)).background(c.accent).press("إضافة الرابط", .95f, Hap.Light) {
                        val r = Spotify.parse(link)
                        if (r == null) Ui.toast(Icon.X, "الرابط ليس من Spotify")
                        else { PodStore.addLink(r.url, r.label); link = ""; Ui.toast(Icon.Check, "أُضيف الرابط") }
                    }.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt("إضافة", T.headline, Color.White) }
            }
        }
        items(links, key = { "l" + it.first }, contentType = { "link" }) { (u, label) ->
            val r = Spotify.parse(u)
            Row(
                Modifier.fillMaxWidth().height(56.dp).press("فتح في Spotify", .98f) { Spotify.open(ctx, u) }.padding(start = d.e),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF1DB954)), contentAlignment = Alignment.Center) { Ic(Icon.Wave, Color.Black, 20.dp, stroke = 2.4f) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Txt(label.ifBlank { r?.label ?: "محتوى" }, T.body)
                    Txt(r?.uri ?: u, T.caption1.copy(fontFamily = T.num.fontFamily), c.text2)
                }
                Box(Modifier.size(44.dp).press("حذف الرابط", .9f) { PodStore.removeLink(u) }, contentAlignment = Alignment.Center) { Ic(Icon.X, c.text2, 16.dp) }
            }
        }
        item("sp-app", "spapp") {
            Txt(
                if (Spotify.installed(ctx)) "افتح Spotify" else "ثبّت Spotify من المتجر", T.body, c.accent,
                Modifier.padding(horizontal = d.e, vertical = 10.dp).press("Spotify", .97f) {
                    if (Spotify.installed(ctx)) Spotify.open(ctx, "https://open.spotify.com") else Spotify.installFromStore(ctx)
                },
            )
        }

        // ---------- اكتشاف: عربي / English ----------
        item("seg", "seg") {
            Row(Modifier.padding(start = d.e, end = d.e, top = 24.dp, bottom = 8.dp).fillMaxWidth().height(32.dp).clip(RoundedCornerShape(9.dp)).background(c.fill3).padding(2.dp)) {
                listOf("عربي", "English").forEachIndexed { i, l ->
                    Box(
                        Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(7.dp)).background(if (lang == i) (if (c.dark) c.bg3 else Color.White) else Color.Transparent)
                            .press(l, .97f, Hap.Light) { lang = i },
                        contentAlignment = Alignment.Center,
                    ) { Txt(l, T.footnote.copy(fontWeight = if (lang == i) FontWeight.SemiBold else FontWeight.Medium)) }
                }
            }
        }
        item("h-top", "sh") { SectionHeader(if (lang == 0) "الأكثر استماعًا" else "Top Podcasts", Modifier.padding(start = d.e, end = d.e, top = 8.dp, bottom = 12.dp)) }
        item("top", "hrow") {
            val l = top
            when {
                l == null -> Row(Modifier.padding(horizontal = d.e), horizontalArrangement = Arrangement.spacedBy(12.dp)) { repeat(3) { Skeleton(Modifier.size(sq), R10) } }
                l.isEmpty() -> Txt("تعذّر التحميل. تحقق من الاتصال.", T.footnote, c.text2, Modifier.padding(horizontal = d.e))
                else -> HRow(l, key = { it.id }) { s -> ShowSquare(s, sq) }
            }
        }
        item("h-cat", "sh") { SectionHeader(if (lang == 0) "الفئات" else "Categories", Modifier.padding(start = d.e, end = d.e, top = 24.dp, bottom = 12.dp)) }
        item("cats", "cats") {
            val cats = if (lang == 0) PodcastRepo.AR else PodcastRepo.EN
            LazyRow(contentPadding = PaddingValues(horizontal = d.e), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(cats, key = { it.term }) { cat ->
                    Box(
                        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.fill2)
                            .press(cat.title, .94f, Hap.Light) { Ui.push(Route.PodList(cat.title, cat.term, country)) }
                            .padding(horizontal = 18.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) { Txt(cat.title, T.sub) }
                }
            }
        }
        item("note", "note") {
            Txt("البرامج من دليل Apple Podcasts المفتوح، والحلقات تُشغّل من موجز كل برنامج مباشرة.", T.footnote, c.text2, Modifier.padding(horizontal = d.e, vertical = 24.dp), maxLines = 3)
        }
    }
}

/** قائمة برامج: فئة أو نتائج بحث. */
@Composable
fun PodListPage(title: String, term: String, country: String) {
    val ctx = LocalContext.current
    val c = LocalColors.current
    val d = LocalDims.current
    var list by remember(term, country) { mutableStateOf<List<Show>?>(null) }
    LaunchedEffect(term, country) { list = PodcastRepo.search(ctx, term, country, 40) }
    Page(title, null, back = true) {
        item("t", "lt") { Txt(title, T.largeTitle, modifier = Modifier.padding(horizontal = d.e, vertical = 4.dp), maxLines = 2) }
        val l = list
        when {
            l == null -> items(6, contentType = { "sk" }) { Row(Modifier.padding(horizontal = d.e, vertical = 6.dp)) { Skeleton(Modifier.size(64.dp), R10) } }
            l.isEmpty() -> item("e", "empty") { EmptyState(Icon.Mic, "لا برامج", "لم نجد نتائج. تحقق من الاتصال أو جرّب كلمة أخرى.") }
            else -> items(l, key = { it.id }, contentType = { "show" }) { s ->
                Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).press(s.title, .98f) { Ui.push(s.route()) }.padding(horizontal = d.e, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ArtImage(s.art(), Modifier.size(64.dp), R10, 96.dp, Icon.Mic)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Txt(s.title, T.body, maxLines = 2)
                        Txt(listOf(s.author, s.genre).filter { it.isNotBlank() }.joinToString(" · "), T.footnote, c.text2)
                    }
                }
            }
        }
    }
}

/** صفحة البرنامج: متابعة، وSpotify، ووصف، وترتيب وتصفية، وكل الحلقات. */
@Composable
fun ShowPage(r: Route.ShowR) {
    val ctx = LocalContext.current
    val c = LocalColors.current
    val d = LocalDims.current
    val show = remember(r) { r.show() }
    LaunchedEffect(Unit) { PodStore.ensure(ctx) }
    val follows by PodStore.follows.collectAsState()
    val played by PodStore.played.collectAsState()
    val followed = follows.any { it.id == show.id }
    var data by remember(show.feed) { mutableStateOf<Pair<String, List<Episode>>?>(null) }
    LaunchedEffect(show.feed) { data = PodcastRepo.episodes(ctx, show) }
    var newest by remember { mutableStateOf(true) }
    var unplayedOnly by remember { mutableStateOf(false) }
    var descOpen by remember { mutableStateOf(false) }
    val artS = if (d.tablet) 240.dp else 200.dp

    Page(show.title, null, back = true) {
        item("hdr", "hdr") {
            Column(Modifier.fillMaxWidth().padding(horizontal = d.e), horizontalAlignment = Alignment.CenterHorizontally) {
                ArtImage(show.art(), Modifier.size(artS), R12, artS, Icon.Mic)
                Spacer(Modifier.height(14.dp))
                Txt(show.title, T.title2, align = TextAlign.Center, maxLines = 3)
                Txt(show.author, T.body, c.accent, align = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(if (followed) c.fill2 else c.accent)
                            .press(if (followed) "إلغاء المتابعة" else "متابعة", .95f, Hap.Success) {
                                val now = PodStore.toggleFollow(show)
                                Ui.toast(if (now) Icon.Check else Icon.X, if (now) "تتابع «${show.title}»" else "ألغيت المتابعة")
                            }.padding(horizontal = 22.dp),
                        contentAlignment = Alignment.Center,
                    ) { Txt(if (followed) "تتابعه" else "متابعة", T.headline, if (followed) c.text else Color.White) }
                    Box(
                        Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(c.fill2)
                            .press("افتح في Spotify", .95f) { Spotify.open(ctx, Spotify.searchUrl(show.title)) }.padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) { Txt("في Spotify", T.headline, Color(0xFF1DB954)) }
                    Box(Modifier.size(44.dp).clip(CircleShape).background(c.fill2).press("مشاركة", .9f) { Ui.shareText(ctx, show.title + "\n" + show.feed) }, contentAlignment = Alignment.Center) { Ic(Icon.Share, c.accent, 20.dp) }
                }
                val desc = data?.first.orEmpty()
                if (desc.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Txt(desc, T.footnote, c.text2, Modifier.press(if (descOpen) "عرض أقل" else "عرض المزيد", 1f) { descOpen = !descOpen }, maxLines = if (descOpen) 30 else 3, align = TextAlign.Center)
                }
            }
        }
        item("ctl", "ctl") { PodControls(Modifier.padding(horizontal = d.e, vertical = 12.dp)) }
        val eps = data?.second
        if (eps == null) {
            items(5, contentType = { "sk" }) { Row(Modifier.padding(horizontal = d.e, vertical = 10.dp)) { Skeleton(Modifier.fillMaxWidth().height(70.dp), R10) } }
            return@Page
        }
        if (eps.isEmpty()) {
            item("e", "empty") { EmptyState(Icon.Mic, "لا حلقات", "تعذّر قراءة موجز البرنامج. تحقق من الاتصال.") }
            return@Page
        }
        item("tools", "tools") {
            Row(Modifier.fillMaxWidth().padding(horizontal = d.e, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt("${eps.size} حلقة", T.headline, modifier = Modifier.weight(1f))
                Chip(if (newest) "الأحدث أولًا" else "الأقدم أولًا", "الترتيب") { newest = !newest }
                Spacer(Modifier.width(8.dp))
                Chip(if (unplayedOnly) "غير المسموعة" else "الكل", "التصفية") { unplayedOnly = !unplayedOnly }
            }
        }
        val shown = eps.let { if (newest) it else it.reversed() }.filter { !unplayedOnly || it.key !in played }
        items(shown, key = { it.key }, contentType = { "ep" }) { e -> EpisodeRow(e) }
    }
}
