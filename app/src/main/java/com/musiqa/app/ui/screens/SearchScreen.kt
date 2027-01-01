package com.musiqa.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.Album
import com.musiqa.app.data.Artist
import com.musiqa.app.data.LyricsRepo
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.Net
import com.musiqa.app.data.RadioRepo
import com.musiqa.app.data.Song
import com.musiqa.app.data.Station
import com.musiqa.app.data.Store
import com.musiqa.app.data.Track
import com.musiqa.app.data.normalizeAr
import com.musiqa.app.player.Player
import com.musiqa.app.ui.Item
import com.musiqa.app.ui.Route
import com.musiqa.app.ui.Tab
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.AlbumCard
import com.musiqa.app.ui.components.ArtistCircle
import com.musiqa.app.ui.components.EmptyState
import com.musiqa.app.ui.components.HRow
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.LargeTitle
import com.musiqa.app.ui.components.Page
import com.musiqa.app.ui.components.SongRow
import com.musiqa.app.ui.components.StationRow
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.grid
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.Motion
import com.musiqa.app.ui.theme.T
import kotlinx.coroutines.delay

private data class Results(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val stations: List<Station> = emptyList(),
    val lyrics: List<Pair<Song, String>> = emptyList(),
) {
    val empty get() = songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && stations.isEmpty() && lyrics.isEmpty()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen() {
    val ctx = LocalContext.current
    val c = LocalColors.current
    val d = LocalDims.current
    val lib by MediaRepo.lib.collectAsState()
    val searches by Store.searches.collectAsState()
    val favs by Store.favs.collectAsState()
    val pls by Store.playlists.collectAsState()
    val state = rememberLazyListState()
    var seg by remember { mutableIntStateOf(0) }
    var q by remember { mutableStateOf("") }
    var res by remember { mutableStateOf(Results()) }
    var loadingStations by remember { mutableStateOf(false) }

    // تأخير 300ms بعد التوقف عن الكتابة
    LaunchedEffect(Ui.query) { delay(300); q = normalizeAr(Ui.query) }
    LaunchedEffect(q, seg, lib, favs) {
        if (q.isEmpty()) { res = Results(); return@LaunchedEffect }
        fun m(s: String) = normalizeAr(s).contains(q)
        if (seg == 0) {
            val songs = lib.songs.filter { m(it.title) || m(it.artist) }.take(8)
            val albums = lib.albums.filter { m(it.title) || m(it.artist) }.take(10)
            val artists = lib.artists.filter { m(it.name) }.take(10)
            val lyr = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { LyricsRepo.searchCached(ctx, lib, q, 5) }
            res = Results(songs, albums, artists, emptyList(), lyr)
            if (q.length >= 2 && Net.online(ctx)) {
                loadingStations = true
                val st = RadioRepo.search(ctx, Ui.query.trim(), 10)
                loadingStations = false
                res = res.copy(stations = st)
            }
        } else {
            val songs = lib.songs.filter { "s:${it.id}" in favs && (m(it.title) || m(it.artist)) }.take(20)
            val albums = lib.albums.filter { "al:${it.id}" in favs && (m(it.title) || m(it.artist)) }
            val artists = lib.artists.filter { "ar:${it.name}" in favs && m(it.name) }
            res = Results(songs, albums, artists)
        }
    }

    if (!Ui.searchActive) {
        Page("بحث", Tab.Search, state = state) {
            item("lt", "lt") { LargeTitle("بحث", state) { Ui.push(Route.SettingsR) } }
            if (searches.isNotEmpty()) {
                item("h-rec", "sh") {
                    Row(Modifier.fillMaxWidth().padding(start = d.e, end = d.e - 10.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Txt("عمليات البحث الأخيرة", T.headline, modifier = Modifier.weight(1f))
                        Box(Modifier.heightIn(min = 44.dp).press("مسح", .94f) { Store.clearSearches() }.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Txt("مسح", T.sub.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), c.accent)
                        }
                    }
                }
                item("rec", "chips") {
                    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = d.e), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(searches, key = { it }) { s ->
                            Row(
                                Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(c.fill3)
                                    .press(s, .96f) { Ui.enterSearch(ctx); Ui.query = s }
                                    .padding(start = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Txt(s, T.sub)
                                Box(Modifier.size(36.dp).press("إزالة", .9f) { Store.removeSearch(s) }, contentAlignment = Alignment.Center) { Ic(Icon.X, c.text2, 14.dp, stroke = 2.4f) }
                            }
                        }
                    }
                }
            }
            item("h-cat", "sh") { Txt("تصفح الفئات", T.title2, modifier = Modifier.padding(start = d.e, end = d.e, top = 24.dp, bottom = 12.dp)) }
            grid("cats", CATEGORIES.withIndex().toList(), d.cols, 12.dp, 12.dp, d.e, key = { it.index }) { (i, cat) ->
                MoodTileFill(cat) { Ui.push(Route.SeeAll("cat:$i", cat.name)) }
            }
        }
        return
    }

    // ---------- الوضع النشط ----------
    fun saveQ(s: String) = Store.addSearch(Ui.query.ifBlank { s })
    Page("", Tab.Search, state = state, topSpacer = false) {
        stickyHeader(key = "seg", contentType = "seg") { Segmented(seg) { seg = it } }
        if (q.isEmpty()) {
            if (searches.isNotEmpty()) {
                item("h", "sh") { Txt("عمليات البحث الأخيرة", T.headline, modifier = Modifier.padding(start = d.e, top = 12.dp, bottom = 4.dp)) }
                items(searches, key = { "r$it" }, contentType = { "rq" }) { s ->
                    Row(
                        Modifier.fillMaxWidth().height(48.dp).press(s, .99f) { Ui.query = s }.padding(horizontal = d.e),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Ic(Icon.Clock, c.text2, 18.dp)
                        Spacer(Modifier.width(12.dp))
                        Txt(s, T.body, modifier = Modifier.weight(1f))
                    }
                }
            } else if (seg == 1 && pls.isEmpty() && favs.isEmpty()) {
                item("e", "empty") { EmptyState(Icon.Lib, "ابحث في مكتبتك", "ميّز أغانيك بنجمة لتجدها هنا بسرعة.") }
            }
            return@Page
        }
        if (res.empty && !loadingStations) {
            item("none", "empty") { EmptyState(Icon.Search, "لا نتائج", "لا نتائج لـ«${Ui.query.trim()}». جرّب كلمة أخرى أو تهجئة مختلفة.") }
            return@Page
        }
        if (res.artists.isNotEmpty()) {
            item("h-ar", "sh") { ResHeader("الفنانون") }
            item("ar", "hrow") { HRow(res.artists, key = { it.name }) { a -> ArtistCircle(a, 100.dp) { saveQ(a.name); Ui.push(Route.ArtistR(a.name)) } } }
        }
        if (res.songs.isNotEmpty()) {
            item("h-so", "sh") { ResHeader("الأغاني") }
            items(res.songs, key = { "s" + it.id }, contentType = { "song" }) { s ->
                SongRow(s, { saveQ(s.title); Player.playList(res.songs.map { Track.of(it) }, res.songs.indexOf(s), "نتائج البحث") })
            }
        }
        if (res.albums.isNotEmpty()) {
            item("h-al", "sh") { ResHeader("الألبومات") }
            item("al", "hrow") { HRow(res.albums, key = { it.id }) { a -> AlbumCard(a, 140.dp, { saveQ(a.title); Ui.push(Route.AlbumR(a.id)) }) } }
        }
        if (res.lyrics.isNotEmpty()) {
            item("h-ly", "sh") { ResHeader("في الكلمات") }
            items(res.lyrics, key = { "l" + it.first.id }, contentType = { "song" }) { (s, line) ->
                SongRow(s, { saveQ(s.title); Player.playTrack(Track.of(s), "نتائج البحث") }, subtitle = "«$line»")
            }
        }
        if (res.stations.isNotEmpty() || loadingStations) {
            item("h-st", "sh") { ResHeader("محطات الراديو") }
            items(res.stations, key = { "st" + it.uuid }, contentType = { "st" }) { st ->
                StationRow(st) { saveQ(st.name); Player.playTrack(Track.of(st), st.name) }
            }
        }
    }
}

@Composable
private fun ResHeader(t: String) {
    Txt(t, T.title2, modifier = Modifier.padding(start = LocalDims.current.e, end = LocalDims.current.e, top = 20.dp, bottom = 8.dp))
}

/** المفتاح المقسّم: 32 بحشو 2، وحبة 7 (9 − 2). */
@Composable
fun Segmented(sel: Int, onSel: (Int) -> Unit) {
    val c = LocalColors.current
    val d = LocalDims.current
    val ctx = LocalContext.current
    val pos by animateFloatAsState(sel.toFloat(), Motion.soft(), label = "seg")
    Box(Modifier.fillMaxWidth().background(c.bg).padding(top = d.safeTop + 4.dp, bottom = 8.dp).padding(horizontal = d.e)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(32.dp).clip(RoundedCornerShape(9.dp)).background(c.fill3).padding(2.dp)) {
            val w = maxWidth / 2
            Box(
                Modifier.width(w).fillMaxHeight()
                    .graphicsLayer { translationX = -pos * w.toPx() }
                    .offset(x = 0.dp)
                    .clip(RoundedCornerShape(7.dp)).background(if (c.dark) c.bg3.copy(alpha = .9f) else androidx.compose.ui.graphics.Color.White),
            )
            Row(Modifier.fillMaxWidth().fillMaxHeight()) {
                listOf("كتالوج الموسيقى", "مكتبتك").forEachIndexed { i, l ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight().press(l, .97f, Hap.Light) { onSel(i); com.musiqa.app.ui.theme.Haptics.fire(ctx, Hap.Light) },
                        contentAlignment = Alignment.Center,
                    ) { Txt(l, if (sel == i) T.footnote.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) else T.footnote.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)) }
                }
            }
        }
    }
}
