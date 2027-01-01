package com.musiqa.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import com.musiqa.app.ui.components.press
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.Song
import com.musiqa.app.data.Store
import com.musiqa.app.data.Track
import com.musiqa.app.data.songsCount
import com.musiqa.app.player.Player
import com.musiqa.app.ui.Item
import com.musiqa.app.ui.Route
import com.musiqa.app.ui.Tab
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.AlbumCard
import com.musiqa.app.ui.components.ArtImage
import com.musiqa.app.ui.components.BannerCard
import com.musiqa.app.ui.components.EmptyState
import com.musiqa.app.ui.components.EqBars
import com.musiqa.app.ui.components.HRow
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.LargeTitle
import com.musiqa.app.ui.components.MoreBtn
import com.musiqa.app.ui.components.Page
import com.musiqa.app.ui.components.R6
import com.musiqa.app.ui.components.SectionHeader
import com.musiqa.app.ui.components.SquareCard
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.art
import com.musiqa.app.ui.components.ctxTarget
import com.musiqa.app.ui.components.currentKey
import com.musiqa.app.ui.components.grid
import com.musiqa.app.ui.components.isPlaying
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.T

/** مؤشر الترتيب: ▲ صعود، ▼ هبوط، ● جديد، – ثابت. */
enum class Move { Up, Down, New, Same }

fun rankMoves(top: List<Song>): Map<Long, Move> {
    val snap = Store.rankSnap.value
    return top.withIndex().associate { (i, s) ->
        val prev = snap[s.id]
        s.id to when {
            prev == null -> Move.New
            prev > i + 1 -> Move.Up
            prev < i + 1 -> Move.Down
            else -> Move.Same
        }
    }
}

@Composable
fun RankMark(rank: Int, move: Move) {
    val c = LocalColors.current
    Column(Modifier.width(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Txt(rank.toString(), T.headline.copy(fontFamily = T.num.fontFamily))
        when (move) {
            Move.Up -> Ic(Icon.Up, c.success, 12.dp, stroke = 3f)
            Move.Down -> Ic(Icon.Down, c.text2, 12.dp, stroke = 3f)
            Move.New -> Box(Modifier.size(6.dp).background(c.accent, androidx.compose.foundation.shape.CircleShape))
            Move.Same -> Txt("–", T.caption2, c.text2)
        }
    }
    Spacer(Modifier.width(6.dp))
}

/** صف مضغوط داخل عمود أفقي (4 صفوف للعمود). */
@Composable
fun ColSongRow(song: Song, onClick: () -> Unit, lead: (@Composable () -> Unit)? = null, sep: Boolean = true) {
    val c = LocalColors.current
    val cur = currentKey() == "s:${song.id}"
    val playing = isPlaying()
    Column {
        Row(
            Modifier.fillMaxWidth().height(56.dp).ctxTarget(Item.S(song), song.title, row = true, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            lead?.invoke()
            Box {
                ArtImage(song.art(), Modifier.size(48.dp), R6, 48.dp, Icon.Note)
                if (cur) Box(Modifier.size(48.dp).background(Color.Black.copy(alpha = .42f), R6), contentAlignment = Alignment.Center) { EqBars(playing, Color.White) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Txt(song.title, T.body, if (cur) c.accent else c.text)
                Txt(song.artist, T.footnote, c.text2)
            }
            MoreBtn(Item.S(song), c.text)
        }
        if (sep) Box(Modifier.fillMaxWidth().padding(start = 60.dp).height(.5.dp).background(c.sep))
    }
}

@Composable
fun SongColumns(songs: List<Song>, colW: Dp, ctxName: String, lead: (@Composable (Int) -> Unit)? = null) {
    val cols = songs.withIndex().toList().chunked(4)
    HRow(cols, key = { it.first().value.id }) { col ->
        Column(Modifier.width(colW)) {
            col.forEachIndexed { k, (i, s) ->
                ColSongRow(s, { Player.playList(songs.map { Track.of(it) }, i, ctxName) }, lead?.let { l -> @Composable { l(i) } }, sep = k < col.lastIndex)
            }
        }
    }
}

@Composable
fun NewScreen() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val d = LocalDims.current
    val lib by MediaRepo.lib.collectAsState()
    val hidden by Store.hidden.collectAsState()
    val plays by Store.plays.collectAsState()
    val state = rememberLazyListState()
    val banners = remember(lib, hidden) { recentlyAddedAlbums(lib, hidden, 6) }
    val latest = remember(lib) { recentlyAddedSongs(lib, 24) }
    val releases = remember(lib, hidden) { newReleases(lib, hidden, 20) }
    val top = remember(lib, plays) { topSongs(lib, 20) }
    LaunchedEffect(top) { if (top.isNotEmpty()) Store.maybeSnapshotRanks(top.map { it.id }) }
    val moves = remember(top) { rankMoves(top) }
    val lists = remember(lib, plays) { listOf("recent", "top", "fav", "daily", "forgotten").mapNotNull { resolveList(it, lib) }.filter { it.songs.isNotEmpty() } }
    val colW = if (d.tablet) 360.dp else (d.width - d.e * 2 - 24.dp).coerceAtMost(330.dp)
    val bannerW = if (d.tablet) 420.dp else (d.width - d.e * 2).coerceAtMost(334.dp)
    val sq = if (d.tablet) d.cell(d.cols + 1) else 154.dp

    Page("جديد", Tab.New, state = state) {
        item("lt", "lt") { LargeTitle("جديد", state) { Ui.push(Route.SettingsR) } }
        if (lib.scanned && lib.songs.isEmpty()) {
            item("empty", "empty") { EmptyState(Icon.Grid, "لا جديد بعد", "عندما تضيف أغاني إلى جهازك ستظهر هنا أحدث الإضافات والإصدارات.", "افتح الراديو") { Ui.selectTab(Tab.Radio, ctx) } }
        }
        if (banners.isNotEmpty()) {
            item("ban", "hrow") {
                Box(Modifier.padding(top = 8.dp)) {
                    HRow(banners, key = { it.id }) { a ->
                        BannerCard("أُضيف حديثًا", a.title, a.artist, a.art(), bannerW, Item.Al(a)) { Ui.push(Route.AlbumR(a.id)) }
                    }
                }
            }
        }
        if (latest.isNotEmpty()) {
            item("h-lat", "sh") { SectionHeader("أحدث الأغاني", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 8.dp)) { Ui.push(Route.PlaylistR("recent")) } }
            item("lat", "hrow") { SongColumns(latest, colW, "أحدث الأغاني") }
        }
        if (releases.isNotEmpty()) {
            item("h-rel", "sh") { SectionHeader("إصدارات جديدة", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) { Ui.push(Route.SeeAll("releases", "إصدارات جديدة")) } }
            item("rel", "hrow") { HRow(releases, key = { it.id }) { a -> AlbumCard(a, sq, { Ui.push(Route.AlbumR(a.id)) }) } }
        }
        if (lists.isNotEmpty()) {
            item("h-pl", "sh") { SectionHeader("قوائم محدّثة", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) }
            item("pl", "hrow") { HRow(lists, key = { it.id }) { l -> SquareCard(l.title, songsCount(l.songs.size), l.art, sq, null, { Ui.push(Route.PlaylistR(l.id)) }, Icon.PList) } }
        }
        if (top.isNotEmpty()) {
            item("h-top", "sh") { SectionHeader("أفضل الأغاني", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 8.dp), sub = "حسب استماعك على هذا الجهاز") { Ui.push(Route.SeeAll("top", "أفضل الأغاني")) } }
            item("top", "hrow") { SongColumns(top, colW, "أفضل الأغاني") { i -> RankMark(i + 1, moves[top[i].id] ?: Move.Same) } }
        }
        item("h-more", "sh") { SectionHeader("المزيد للاستكشاف", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) }
        grid("cat", CATEGORIES.withIndex().toList(), d.cols, 12.dp, 12.dp, d.e, key = { it.index }) { (i, cat) ->
            MoodTileFill(cat) { Ui.push(Route.SeeAll("cat:$i", cat.name)) }
        }
    }
}

@Composable
fun MoodTileFill(cat: Category, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 10f)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(cat.c1, cat.c2)))
            .press(cat.name, onClick = onClick)
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
        contentAlignment = Alignment.BottomStart,
    ) { Txt(cat.name, T.headline.copy(fontWeight = FontWeight.Bold), Color.White, maxLines = 2) }
}
