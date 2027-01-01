package com.musiqa.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.Net
import com.musiqa.app.data.RadioRepo
import com.musiqa.app.data.Station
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
import com.musiqa.app.ui.components.StationRow
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.WideCard
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.T
import kotlinx.coroutines.launch

@Composable
fun RadioScreen() {
    val ctx = LocalContext.current
    val d = LocalDims.current
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    val local = RadioData.local.watch()
    val top = RadioData.top.watch()
    val arabic = RadioData.arabic.watch()
    val talk = RadioData.talk.watch()
    val state = rememberLazyListState()
    var online by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { online = Net.online(ctx); RadioData.load(ctx) }

    val liveW = if (d.tablet) 360.dp else (d.width - d.e * 2 - 24.dp).coerceAtMost(330.dp)
    val liveH = liveW * (350f / 330f)
    val wide = if (d.tablet) 280.dp else 238.dp
    fun play(st: Station) = Player.playTrack(Track.of(st), st.name)

    Page("الراديو", Tab.Radio, state = state) {
        item("lt", "lt") { LargeTitle("الراديو", state) { Ui.push(Route.SettingsR) } }
        val nothing = local.isNullOrEmpty() && top.isNullOrEmpty() && arabic.isNullOrEmpty()
        if (nothing && (local != null || !online)) {
            item("off", "empty") {
                EmptyState(Icon.Globe, "لا يوجد اتصال", "الراديو يحتاج إلى الإنترنت. تأكد من الاتصال ثم حاول مجددًا.", "إعادة المحاولة") {
                    scope.launch { online = Net.online(ctx); RadioData.load(ctx, force = true) }
                }
            }
            return@Page
        }
        val live = (local.orEmpty().ifEmpty { arabic.orEmpty() }).take(10)
        item("h-live", "sh") { SectionHeader("بث مباشر", Modifier.padding(start = d.e, end = d.e, top = 8.dp, bottom = 12.dp)) { Ui.push(Route.Stations("محطات بلدك", "__local")) } }
        item("live", "hrow") {
            if (live.isEmpty()) {
                Row(Modifier.padding(horizontal = d.e)) { Skeleton(Modifier.size(liveW, liveH), RoundedCornerShape(12.dp)) }
            } else {
                HRow(live, key = { it.uuid }) { st -> LiveCard(st, liveW, liveH, { play(st) }) { Ui.sheet = SheetReq.StationInfo(st) } }
            }
        }
        if (!top.isNullOrEmpty()) {
            item("h-top", "sh") { SectionHeader("أبرز المحطات", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp), sub = "الأكثر استماعًا في الدليل المفتوح") { Ui.push(Route.Stations("أبرز المحطات", "__top")) } }
            item("top", "hrow") {
                HRow(top, key = { it.uuid }) { st -> WideCard(st.name, st.country.ifBlank { st.tags.firstOrNull() ?: "" }, Track.of(st).art, wide, Item.St(st)) { play(st) } }
            }
        }
        item("h-gen", "sh") { SectionHeader("محطات حسب النوع", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) }
        item("gen", "hrow") {
            HRow(RadioRepo.GENRES, key = { it.second }) { (name, tag) ->
                Box(
                    Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.fill2)
                        .press(name, haptic = com.musiqa.app.ui.theme.Hap.Light) { Ui.push(Route.Stations(name, tag)) }
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt(name, T.sub) }
            }
        }
        if (!arabic.isNullOrEmpty()) {
            item("h-ar", "sh") { SectionHeader("محطات عربية", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 4.dp)) { Ui.push(Route.Stations("محطات عربية", "__arabic")) } }
            items(arabic.take(6), key = { "ar" + it.uuid }, contentType = { "st" }) { st -> StationRow(st) { play(st) } }
        }
        if (!talk.isNullOrEmpty()) {
            item("h-talk", "sh") { SectionHeader("أخبار وحوارات", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) { Ui.push(Route.Stations("أخبار وحوارات", "__talk")) } }
            item("talk", "hrow") {
                HRow(talk, key = { it.uuid }) { st -> WideCard(st.name, st.country, Track.of(st).art, wide, Item.St(st)) { play(st) } }
            }
        }
        item("note", "note") {
            Txt(
                "المحطات من دليل Radio Browser المفتوح، وتُبث من مواقعها مباشرة.", T.footnote, c.text2,
                Modifier.padding(horizontal = d.e, vertical = 24.dp), maxLines = 2,
            )
        }
        item("sp", "sp") { Spacer(Modifier.height(1.dp).width(1.dp)) }
    }
}

/** صفحة قائمة محطات (حسب النوع أو «عرض الكل»). */
@Composable
fun StationsPage(title: String, tag: String) {
    val ctx = LocalContext.current
    var list by remember(tag) { mutableStateOf<List<Station>?>(null) }
    LaunchedEffect(tag) {
        list = when (tag) {
            "__local" -> RadioRepo.local(ctx, com.musiqa.app.data.Store.settings.value.radioCountry, 80)
            "__top" -> RadioRepo.top(ctx, 60)
            "__arabic" -> RadioRepo.arabic(ctx, 80)
            "__talk" -> RadioRepo.arabicTag(ctx, "news", 60)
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
            l.isEmpty() -> item("e", "empty") { EmptyState(Icon.Radio, "لا محطات", "لم نجد محطات متاحة الآن. تحقق من الاتصال أو جرّب نوعًا آخر.") }
            else -> items(l, key = { it.uuid }, contentType = { "st" }) { st -> StationRow(st) { Player.playTrack(Track.of(st), title) } }
        }
    }
}
