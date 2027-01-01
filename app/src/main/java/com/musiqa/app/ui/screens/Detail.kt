package com.musiqa.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.Art
import com.musiqa.app.data.ArtColors
import com.musiqa.app.data.ArtRef
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.Song
import com.musiqa.app.data.Store
import com.musiqa.app.data.Track
import com.musiqa.app.data.fmtTotal
import com.musiqa.app.data.songsCount
import com.musiqa.app.player.Player
import com.musiqa.app.ui.Item
import com.musiqa.app.ui.Route
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.AlbumCard
import com.musiqa.app.ui.components.ArtImage
import com.musiqa.app.ui.components.EmptyState
import com.musiqa.app.ui.components.HRow
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.MoreBtn
import com.musiqa.app.ui.components.Page
import com.musiqa.app.ui.components.R12
import com.musiqa.app.ui.components.SectionHeader
import com.musiqa.app.ui.components.SongRow
import com.musiqa.app.ui.components.StationRow
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.art
import com.musiqa.app.ui.components.grid
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.T

@Composable
fun PlayShuffleRow(modifier: Modifier = Modifier, onPlay: () -> Unit, onShuffle: () -> Unit) {
    val c = LocalColors.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(Triple("تشغيل", Icon.Play, onPlay), Triple("عشوائي", Icon.Shuffle, onShuffle)).forEach { (l, ic, f) ->
            Row(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).background(c.fill2).press(l, haptic = Hap.Soft, onClick = f),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Ic(ic, c.accent, 20.dp, stroke = 2.2f)
                Spacer(Modifier.width(6.dp))
                Txt(l, T.headline, c.accent)
            }
        }
    }
}

private fun playAll(songs: List<Song>, i: Int, name: String, shuffle: Boolean? = null) =
    Player.playList(songs.map { Track.of(it) }, i, name, shuffle)

// ---------------- الألبوم الكلاسيكي ----------------
@Composable
fun AlbumPage(id: Long) {
    val c = LocalColors.current
    val d = LocalDims.current
    val lib by MediaRepo.lib.collectAsState()
    val a = lib.album(id)
    if (a == null) {
        Page("", null, back = true) { item("e") { EmptyState(Icon.Album, "الألبوم غير متاح", "ربما حُذفت ملفاته من الجهاز.") } }
        return
    }
    val coverSize = if (d.tablet) 300.dp else 242.dp
    Page(a.title, null, back = true, topActions = { MoreBtn(Item.Al(a), c.accent) }) { pull ->
        item("cover", "cover") {
            Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                ArtImage(
                    a.art(),
                    Modifier.size(coverSize).graphicsLayer {
                        val k = 1f + pull() / (coverSize.toPx() * 2.2f)
                        scaleX = k; scaleY = k; transformOrigin = TransformOrigin(.5f, 1f)
                    },
                    R12, coverSize, Icon.Album,
                )
            }
        }
        item("meta", "meta") {
            Column(Modifier.fillMaxWidth().padding(horizontal = d.e, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt(a.title, T.title2, align = TextAlign.Center, maxLines = 2)
                Txt(a.artist, T.title2.copy(fontWeight = FontWeight.Normal), c.accent, Modifier.press(a.artist, .97f) { Ui.push(Route.ArtistR(a.artist)) }, align = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Txt(listOfNotNull(a.genre, a.year.takeIf { it > 0 }?.toString()).joinToString(" · "), T.caption1, c.text2)
                Spacer(Modifier.height(16.dp))
                PlayShuffleRow(Modifier, { playAll(a.songs, 0, a.title, false) }) { playAll(a.songs, 0, a.title, true) }
            }
        }
        items(a.songs, key = { it.id }, contentType = { "song" }) { s ->
            SongRow(s, { playAll(a.songs, a.songs.indexOf(s), a.title) }, number = (s.track % 1000).takeIf { it > 0 } ?: (a.songs.indexOf(s) + 1), showArt = false, subtitle = if (s.artist != a.artist) s.artist else "")
        }
        item("foot", "foot") {
            Txt("${songsCount(a.songs.size)}، ${fmtTotal(a.durationMs)}", T.footnote, c.text2, Modifier.padding(horizontal = d.e, vertical = 16.dp))
        }
        val more = lib.artist(a.artist)?.albums?.filter { it.id != a.id }.orEmpty()
        if (more.isNotEmpty()) {
            item("h-more", "sh") { SectionHeader("المزيد من ${a.artist}", Modifier.padding(horizontal = d.e, vertical = 12.dp)) }
            item("more", "hrow") { HRow(more, key = { it.id }) { x -> AlbumCard(x, 154.dp, { Ui.push(Route.AlbumR(x.id)) }) } }
        }
    }
}

@Composable
private fun rememberArtColors(ref: ArtRef): ArtColors {
    val ctx = LocalContext.current
    var col by remember(ref.key) { mutableStateOf(Art.colorsCached(ref) ?: Art.genColors(ref.seed)) }
    LaunchedEffect(ref.key) { col = Art.colors(ctx, ref) }
    return col
}

@Composable
private fun TintedSurface(anchor: Color, content: @Composable () -> Unit) {
    val base = LocalColors.current
    CompositionLocalProvider(
        LocalColors provides base.copy(
            dark = true, bg = anchor, text = Color.White, text2 = Color.White.copy(alpha = .70f), text3 = Color.White.copy(alpha = .40f),
            sep = Color.White.copy(alpha = .16f), fill2 = Color.White.copy(alpha = .16f), rowHl = Color.White.copy(alpha = .10f),
            accent = Color.White,
        ),
        content = content,
    )
}

@Composable
private fun ExtendedHero(art: ArtRef, heroH: Dp, anchor: Color, pull: () -> Float, icon: Icon, overlay: @Composable () -> Unit) {
    val density = LocalDensity.current
    val hPx = with(density) { heroH.toPx() }
    Box(Modifier.fillMaxWidth().height(heroH)) {
        ArtImage(
            art,
            Modifier.fillMaxSize().graphicsLayer {
                val k = (hPx + pull()) / hPx
                scaleX = k; scaleY = k; transformOrigin = TransformOrigin(.5f, 1f)
            },
            RoundedCornerShape(0.dp), 720.dp, icon,
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.45f to Color.Transparent, 1f to anchor)))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) { overlay() }
    }
}

/** زر نصي دائري الحواف على السطح الملوّن. */
@Composable
private fun PillBtn(icon: Icon, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = .16f))
            .press(label, .95f, Hap.Light, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Ic(icon, Color.White, 18.dp, stroke = 2.2f)
        Spacer(Modifier.width(6.dp))
        Txt(label, T.sub, Color.White)
    }
}

// ---------------- القائمة التحريرية الممتدة ----------------
@Composable
fun PlaylistPage(id: String) {
    val d = LocalDims.current
    val lib by MediaRepo.lib.collectAsState()
    val pls by Store.playlists.collectAsState()
    val favs by Store.favs.collectAsState()
    val l = remember(id, lib, pls, favs) { resolveList(id, lib) }
    var editing by remember { mutableStateOf(false) }
    if (l == null) {
        Page("", null, back = true) { item("e") { EmptyState(Icon.PList, "القائمة غير متاحة", "ربما حُذفت هذه القائمة.") } }
        return
    }
    val colors = rememberArtColors(l.art)
    val heroH = if (d.tablet) 360.dp else 437.dp
    val userPl = pls.firstOrNull { it.id == id }
    Page(l.title, null, back = true, heroH = heroH, heroTint = colors.anchor, topActions = { if (userPl != null) MoreBtn(Item.Pl(userPl), Color.White, bg = Color.Black.copy(alpha = .32f)) }) { pull ->
        item("hero", "hero") {
            ExtendedHero(l.art, heroH, colors.anchor, pull, Icon.PList) {
                Column(Modifier.padding(horizontal = d.e, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Txt(l.title, T.title1, Color.White, align = TextAlign.Center, maxLines = 2, modifier = Modifier.fillMaxWidth())
                    Txt(l.curator, T.headline, Color.White.copy(alpha = .8f), align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item("body", "tint") {
            TintedSurface(colors.anchor) {
                Column(Modifier.fillMaxWidth().background(colors.anchor).padding(horizontal = d.e).padding(bottom = 12.dp)) {
                    Txt(l.desc, T.footnote, Color.White.copy(alpha = .78f), maxLines = 3)
                    Spacer(Modifier.height(14.dp))
                    if (l.songs.isNotEmpty()) PlayShuffleRow(Modifier, { playAll(l.songs, 0, l.title, false) }) { playAll(l.songs, 0, l.title, true) }
                    if (userPl != null) {
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PillBtn(Icon.Plus, "إضافة أغانٍ", Modifier.weight(1f)) { Ui.push(Route.PickSongs(userPl.id)) }
                            if (l.songs.isNotEmpty()) PillBtn(if (editing) Icon.Check else Icon.Edit, if (editing) "تم" else "تعديل", Modifier.weight(1f)) { editing = !editing }
                        }
                    }
                }
            }
        }
        if (l.songs.isEmpty()) {
            item("empty", "empty") {
                TintedSurface(colors.anchor) {
                    Box(Modifier.background(colors.anchor)) {
                        if (userPl != null) EmptyState(Icon.Note, "القائمة فارغة", "أضف أغانيك مرة واحدة بالتحديد المتعدد.", "إضافة أغانٍ") { Ui.push(Route.PickSongs(userPl.id)) }
                        else EmptyState(Icon.Note, "القائمة فارغة", "ستظهر الأغاني هنا عندما تتوفر.")
                    }
                }
            }
        }
        items(l.songs, key = { it.id }, contentType = { "tsong" }) { s ->
            TintedSurface(colors.anchor) {
                Row(Modifier.background(colors.anchor), verticalAlignment = Alignment.CenterVertically) {
                    if (editing && userPl != null) {
                        Box(
                            Modifier.padding(start = 12.dp).size(44.dp).press("إزالة ${s.title}", .9f, Hap.Medium) { Store.removeFromPlaylist(userPl.id, s.id) },
                            contentAlignment = Alignment.Center,
                        ) { Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xFFFF453A)), contentAlignment = Alignment.Center) { Box(Modifier.size(10.dp, 2.dp).background(Color.White)) } }
                    }
                    Box(Modifier.weight(1f)) { SongRow(s, { if (!editing) playAll(l.songs, l.songs.indexOf(s), l.title) }, trailingMore = !editing) }
                }
            }
        }
        item("foot", "tint") {
            TintedSurface(colors.anchor) {
                Box(Modifier.fillMaxWidth().height(160.dp).background(colors.anchor).padding(horizontal = d.e, vertical = 16.dp)) {
                    Txt("${songsCount(l.songs.size)}، ${fmtTotal(l.songs.sumOf { it.durationMs })}", T.footnote, Color.White.copy(alpha = .7f))
                }
            }
        }
    }
}

// ---------------- الفنان ----------------
@Composable
fun ArtistPage(name: String) {
    val c = LocalColors.current
    val d = LocalDims.current
    val lib by MediaRepo.lib.collectAsState()
    val plays by Store.plays.collectAsState()
    val a = lib.artist(name)
    if (a == null) {
        Page("", null, back = true) { item("e") { EmptyState(Icon.Mic, "الفنان غير متاح", "لا توجد أغانٍ لهذا الفنان على الجهاز.") } }
        return
    }
    val art = a.art()
    val colors = rememberArtColors(art)
    val heroH = if (d.tablet) 360.dp else 437.dp
    val top = remember(a, plays) { a.songs.sortedByDescending { plays[it.id] ?: 0 }.take(5) }
    LaunchedEffect(name) { Store.noteRecent("ar:$name") }
    Page(a.name, null, back = true, heroH = heroH, heroTint = colors.anchor, topActions = { MoreBtn(Item.Ar(a), Color.White, bg = Color.Black.copy(alpha = .32f)) }) { pull ->
        item("hero", "hero") {
            ExtendedHero(art, heroH, colors.anchor, pull, Icon.Mic) {
                Row(Modifier.padding(horizontal = d.e, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Txt(a.name, T.largeTitle, Color.White, Modifier.weight(1f), maxLines = 2)
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(c.accent)
                            .press("تشغيل ${a.name}", .9f, Hap.Soft) { playAll(a.songs.shuffled(), 0, a.name) },
                        contentAlignment = Alignment.Center,
                    ) { Ic(Icon.Play, Color.White, 24.dp) }
                }
            }
        }
        item("h-top", "sh") { SectionHeader("أبرز الأغاني", Modifier.padding(start = d.e, end = d.e, top = 16.dp, bottom = 4.dp)) { Ui.push(Route.SeeAll("artist:$name", a.name)) } }
        items(top, key = { "t" + it.id }, contentType = { "song" }) { s -> SongRow(s, { playAll(top, top.indexOf(s), a.name) }, subtitle = s.album) }
        if (a.albums.isNotEmpty()) {
            item("h-al", "sh") { SectionHeader("الألبومات", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) }
            item("al", "hrow") { HRow(a.albums, key = { it.id }) { x -> AlbumCard(x, 154.dp, { Ui.push(Route.AlbumR(x.id)) }) } }
        }
        item("foot", "foot") { Txt(songsCount(a.songs.size), T.footnote, c.text2, Modifier.padding(horizontal = d.e, vertical = 24.dp)) }
    }
}

// ---------------- «عرض الكل» ----------------
@Composable
fun SeeAllPage(key: String, title: String) {
    val d = LocalDims.current
    val lib by MediaRepo.lib.collectAsState()
    val hidden by Store.hidden.collectAsState()
    val recent by Store.recent.collectAsState()
    val plays by Store.plays.collectAsState()
    Page(title, null, back = true) {
        item("t", "lt") { Txt(title, T.largeTitle, modifier = Modifier.padding(horizontal = d.e, vertical = 4.dp), maxLines = 2) }
        when {
            key == "releases" -> {
                val l = newReleases(lib, hidden, 200)
                grid("rel", l, d.cols, 16.dp, 24.dp, d.e, key = { it.id }) { a -> AlbumCard(a, 154.dp, { Ui.push(Route.AlbumR(a.id)) }, fill = true) }
            }
            key == "top" -> {
                val top = topSongs(lib, 100)
                val moves = rankMoves(top)
                if (top.isEmpty()) item("e") { EmptyState(Icon.Note, "لا ترتيب بعد", "شغّل بعض الأغاني وسيظهر ترتيبها هنا.") }
                items(top.withIndex().toList(), key = { it.value.id }, contentType = { "song" }) { (i, s) ->
                    SongRow(s, { playAll(top, i, title) }, rank = { RankMark(i + 1, moves[s.id] ?: Move.Same) }, subtitle = "${s.artist} · ${plays[s.id] ?: 0} مرة")
                }
            }
            key == "recentPlayed" -> {
                val albums = recent.mapNotNull { k -> if (k.startsWith("al:")) k.removePrefix("al:").toLongOrNull()?.let { lib.album(it) } else null }.filter { it.id !in hidden }
                if (albums.isEmpty()) item("e") { EmptyState(Icon.Clock, "لا سجل بعد", "ما تستمع إليه سيظهر هنا.") }
                grid("rp", albums, d.cols, 16.dp, 24.dp, d.e, key = { it.id }) { a -> AlbumCard(a, 154.dp, { Ui.push(Route.AlbumR(a.id)) }, fill = true) }
            }
            key.startsWith("artist:") -> {
                val a = lib.artist(key.removePrefix("artist:"))
                val songs = a?.songs.orEmpty().sortedByDescending { plays[it.id] ?: 0 }
                items(songs, key = { it.id }, contentType = { "song" }) { s -> SongRow(s, { playAll(songs, songs.indexOf(s), title) }, subtitle = s.album) }
            }
            key.startsWith("cat:") -> {
                val cat = CATEGORIES.getOrNull(key.removePrefix("cat:").toIntOrNull() ?: -1)
                if (cat != null) {
                    val songs = songsForCategory(lib, cat)
                    if (songs.isNotEmpty()) {
                        item("act", "act") { PlayShuffleRow(Modifier.padding(horizontal = d.e, vertical = 8.dp), { playAll(songs, 0, cat.name, false) }) { playAll(songs, 0, cat.name, true) } }
                        items(songs.take(200), key = { it.id }, contentType = { "song" }) { s -> SongRow(s, { playAll(songs, songs.indexOf(s), cat.name) }) }
                    }
                    if (cat.radioTag != null) {
                        item("h-st", "sh") { SectionHeader("محطات ${cat.name}", Modifier.padding(start = d.e, end = d.e, top = 24.dp, bottom = 4.dp)) { Ui.push(Route.Stations(cat.name, cat.radioTag)) } }
                        item("st", "catst") { CategoryStations(cat.radioTag, cat.name) }
                    } else if (songs.isEmpty()) {
                        item("e") { EmptyState(Icon.Note, "لا أغاني في هذه الفئة", "لم نجد أغاني على جهازك بهذا النوع.") }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryStations(tag: String, name: String) {
    val ctx = LocalContext.current
    var list by remember(tag) { mutableStateOf<List<com.musiqa.app.data.Station>?>(null) }
    LaunchedEffect(tag) { list = com.musiqa.app.data.RadioRepo.byTag(ctx, tag, 8) }
    Column { list.orEmpty().forEach { st -> StationRow(st) { Player.playTrack(Track.of(st), name) } } }
}
