package com.musiqa.app.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.ArtRef
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.Store
import com.musiqa.app.data.Track
import com.musiqa.app.data.songsCount
import com.musiqa.app.player.Player
import com.musiqa.app.ui.Item
import com.musiqa.app.ui.Route
import com.musiqa.app.ui.SheetReq
import com.musiqa.app.ui.Tab
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.AlbumCard
import com.musiqa.app.ui.components.ArtImage
import com.musiqa.app.ui.components.EmptyState
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.LargeTitle
import com.musiqa.app.ui.components.MoreBtn
import com.musiqa.app.ui.components.Page
import com.musiqa.app.ui.components.R6
import com.musiqa.app.ui.components.RoundBtn
import com.musiqa.app.ui.components.SongRow
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.art
import com.musiqa.app.ui.components.ctxTarget
import com.musiqa.app.ui.components.grid
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.T

val LIB_ROWS = mapOf(
    "pl" to Pair("قوائم التشغيل", Icon.PList),
    "ar" to Pair("الفنانون", Icon.Mic),
    "al" to Pair("الألبومات", Icon.Album),
    "so" to Pair("الأغاني", Icon.Note),
    "fa" to Pair("المفضلة", Icon.Star),
)

@Composable
fun LibraryScreen() {
    val c = LocalColors.current
    val d = LocalDims.current
    val lib by MediaRepo.lib.collectAsState()
    val hidden by Store.hidden.collectAsState()
    val rows by Store.libRows.collectAsState()
    var editing by remember { mutableStateOf(false) }
    val state = rememberLazyListState()
    val recent = remember(lib, hidden) { recentlyAddedAlbums(lib, hidden, 40) }

    Page("المكتبة", Tab.Library, state = state, topActions = {
        Box(Modifier.heightIn(min = 44.dp).press(if (editing) "تم" else "تعديل", .94f) { editing = !editing }.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Txt(if (editing) "تم" else "تعديل", if (editing) T.headline else T.body, c.accent)
        }
    }) {
        item("lt", "lt") { LargeTitle("المكتبة", state) { Ui.push(Route.SettingsR) } }
        items(rows, key = { "row$it" }, contentType = { "librow" }) { k ->
            val (label, icon) = LIB_ROWS[k] ?: return@items
            Column {
                Row(
                    Modifier.fillMaxWidth().height(48.dp)
                        .then(if (editing) Modifier else Modifier.press(label, .98f) { Ui.push(Route.LibList(k)) })
                        .padding(start = d.e, end = if (editing) 4.dp else d.e),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Ic(icon, c.accent, 26.dp)
                    Spacer(Modifier.width(14.dp))
                    Txt(label, T.body.copy(fontSize = T.title3.fontSize), modifier = Modifier.weight(1f))
                    if (editing) {
                        val i = rows.indexOf(k)
                        RoundBtn(Icon.Up, "تحريك لأعلى", if (i > 0) c.accent else c.text3) {
                            if (i > 0) Store.setLibRows(rows.toMutableList().apply { add(i - 1, removeAt(i)) })
                        }
                        RoundBtn(Icon.Down, "تحريك لأسفل", if (i < rows.lastIndex) c.accent else c.text3) {
                            if (i < rows.lastIndex) Store.setLibRows(rows.toMutableList().apply { add(i + 1, removeAt(i)) })
                        }
                    } else Ic(Icon.Chev, c.text3, 18.dp, stroke = 2.4f)
                }
                Box(Modifier.fillMaxWidth().padding(start = d.e + 40.dp).height(.5.dp).background(c.sep))
            }
        }
        if (lib.scanned && lib.songs.isEmpty()) {
            item("empty", "empty") {
                if (!lib.permission) EmptyState(Icon.Folder, "اسمح بالوصول إلى الموسيقى", "المكتبة تعرض الأغاني المحفوظة على جهازك.", "السماح") { PermissionBridge.request() }
                else EmptyState(Icon.Lib, "مكتبتك فارغة", "لا توجد ملفات صوتية على الجهاز بعد. أضف أغاني وستظهر هنا تلقائيًا.")
            }
        } else if (recent.isNotEmpty()) {
            item("h-rec", "sh") {
                Txt("أُضيف مؤخرًا", T.title2, modifier = Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp))
            }
            grid("rec", recent, d.cols, 16.dp, 24.dp, d.e, key = { it.id }) { a -> AlbumCard(a, 154.dp, { Ui.push(Route.AlbumR(a.id)) }, fill = true) }
        }
    }
}

/** شريط إجراءات التحديد المتعدد. */
@Composable
private fun SelectionBar(count: Int, onPlay: () -> Unit, onNext: () -> Unit, onAdd: () -> Unit) {
    val c = LocalColors.current
    val d = LocalDims.current
    Row(Modifier.fillMaxWidth().padding(horizontal = d.e, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Triple("تشغيل", Icon.Play, onPlay), Triple("التالي", Icon.PNext, onNext), Triple("إلى قائمة", Icon.AddPl, onAdd)).forEach { (l, ic, f) ->
            Row(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp)).background(c.fill2)
                    .press("$l ($count)", .96f, Hap.Light, enabled = count > 0, onClick = f),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Ic(ic, c.accent, 18.dp, stroke = 2.2f)
                Spacer(Modifier.width(6.dp))
                Txt(l, T.sub, c.accent)
            }
        }
    }
}

@Composable
fun LibListPage(kind: String) {
    val c = LocalColors.current
    val d = LocalDims.current
    val lib by MediaRepo.lib.collectAsState()
    val hidden by Store.hidden.collectAsState()
    val pls by Store.playlists.collectAsState()
    val favs by Store.favs.collectAsState()
    val title = LIB_ROWS[kind]?.first ?: ""
    var selecting by remember { mutableStateOf(false) }
    val sel = remember { mutableStateListOf<Long>() }
    val canSelect = kind == "so" || kind == "fa"

    Page(title, null, back = true, topActions = {
        if (canSelect) {
            Box(
                Modifier.heightIn(min = 44.dp).press(if (selecting) "إلغاء" else "تحديد", .94f) { selecting = !selecting; sel.clear() }.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Txt(if (selecting) "إلغاء" else "تحديد", T.body, c.accent) }
        } else {
            Spacer(Modifier.width(44.dp))
        }
    }) {
        item("t", "lt") {
            Txt(if (selecting) (if (sel.isEmpty()) "اختر أغاني" else "${sel.size} محددة") else title, T.largeTitle, modifier = Modifier.padding(horizontal = d.e, vertical = 4.dp))
        }
        when (kind) {
            "pl" -> {
                item("new", "newpl") {
                    Row(
                        Modifier.fillMaxWidth().height(64.dp).press("قائمة تشغيل جديدة", .98f) { Ui.sheet = SheetReq.AddTo(emptyList()) }.padding(horizontal = d.e),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(48.dp).background(c.fill2, R6), contentAlignment = Alignment.Center) { Ic(Icon.Plus, c.accent, 24.dp) }
                        Spacer(Modifier.width(12.dp))
                        Txt("قائمة تشغيل جديدة…", T.body, c.accent)
                    }
                }
                val smart = listOf("fav", "top", "recent").mapNotNull { resolveList(it, lib) }
                items(smart + pls.mapNotNull { resolveList(it.id, lib) }, key = { it.id }, contentType = { "plrow" }) { l ->
                    val userPl = pls.firstOrNull { it.id == l.id }
                    val mod = Modifier.fillMaxWidth().height(64.dp)
                    Row(
                        (if (userPl != null) mod.ctxTarget(Item.Pl(userPl), l.title, row = true) { Ui.push(Route.PlaylistR(l.id)) }
                        else mod.press(l.title, .98f) { Ui.push(Route.PlaylistR(l.id)) }).padding(start = d.e),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtImage(l.art, Modifier.size(48.dp), R6, 48.dp, Icon.PList)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Txt(l.title, T.body)
                            Txt(songsCount(l.songs.size), T.footnote, c.text2)
                        }
                        if (userPl != null) {
                            Box(Modifier.size(44.dp).press("إضافة أغانٍ إلى ${l.title}", .9f) { Ui.push(Route.PickSongs(userPl.id)) }, contentAlignment = Alignment.Center) { Ic(Icon.Plus, c.accent, 20.dp) }
                            MoreBtn(Item.Pl(userPl), c.text)
                        } else Spacer(Modifier.width(d.e))
                    }
                }
            }
            "ar" -> {
                if (lib.artists.isEmpty()) item("e", "empty") { EmptyState(Icon.Mic, "لا فنانين", "ستظهر أسماء الفنانين عند إضافة أغاني إلى الجهاز.") }
                items(lib.artists, key = { it.name }, contentType = { "arrow" }) { a ->
                    Row(
                        Modifier.fillMaxWidth().height(64.dp).ctxTarget(Item.Ar(a), a.name, row = true) { Ui.push(Route.ArtistR(a.name)) }.padding(horizontal = d.e),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtImage(a.albums.firstOrNull()?.art() ?: ArtRef.Gen(a.name.hashCode()), Modifier.size(48.dp), CircleShape, 48.dp, Icon.Mic)
                        Spacer(Modifier.width(12.dp))
                        Txt(a.name, T.body, modifier = Modifier.weight(1f))
                        Ic(Icon.Chev, c.text3, 18.dp, stroke = 2.4f)
                    }
                }
            }
            "al" -> {
                val al = lib.albums.filter { it.id !in hidden }
                if (al.isEmpty()) item("e", "empty") { EmptyState(Icon.Album, "لا ألبومات", "ستظهر الألبومات هنا عند إضافة أغاني.") }
                grid("al", al, d.cols, 16.dp, 24.dp, d.e, key = { it.id }) { a -> AlbumCard(a, 154.dp, { Ui.push(Route.AlbumR(a.id)) }, fill = true) }
            }
            "so", "fa" -> {
                val songs = if (kind == "fa") lib.songs.filter { "s:${it.id}" in favs } else lib.songs
                if (songs.isEmpty()) {
                    item("e", "empty") {
                        if (kind == "fa") EmptyState(Icon.Star, "لا مفضلات بعد", "اضغط مطولًا على أي أغنية واختر «إضافة إلى المفضلة».")
                        else EmptyState(Icon.Note, "لا أغاني", "أضف ملفات صوتية إلى جهازك.")
                    }
                } else if (selecting) {
                    fun picked() = songs.filter { it.id in sel }.map { Track.of(it) }
                    item("bar", "bar") {
                        SelectionBar(
                            sel.size,
                            onPlay = { Player.playList(picked(), 0, title); selecting = false; sel.clear() },
                            onNext = { Player.playNext(picked()); Ui.toast(Icon.PNext, "ستُشغّل بعد الحالية"); selecting = false; sel.clear() },
                            onAdd = { Ui.sheet = SheetReq.AddTo(sel.toList()); selecting = false; sel.clear() },
                        )
                    }
                    item("all", "all") {
                        val allOn = sel.size == songs.size
                        Row(Modifier.fillMaxWidth().height(48.dp).press(if (allOn) "إلغاء تحديد الكل" else "تحديد الكل", 1f, Hap.Light) {
                            if (allOn) sel.clear() else { sel.clear(); sel.addAll(songs.map { it.id }) }
                        }.padding(horizontal = d.e), verticalAlignment = Alignment.CenterVertically) {
                            CheckDot(allOn)
                            Spacer(Modifier.width(12.dp))
                            Txt(if (allOn) "إلغاء تحديد الكل" else "تحديد الكل (${songs.size})", T.body, c.accent)
                        }
                    }
                    items(songs, key = { it.id }, contentType = { "sel" }) { s ->
                        SelectSongRow(s, s.id in sel) { if (s.id in sel) sel.remove(s.id) else sel.add(s.id) }
                    }
                } else {
                    item("act", "act") { PlayShuffleRow(Modifier.padding(horizontal = d.e, vertical = 8.dp), { Player.playList(songs.map { Track.of(it) }, 0, title, shuffle = false) }) { Player.playList(songs.map { Track.of(it) }, 0, title, shuffle = true) } }
                    items(songs, key = { it.id }, contentType = { "song" }) { s ->
                        SongRow(s, { Player.playList(songs.map { Track.of(it) }, songs.indexOf(s), title) })
                    }
                }
            }
        }
    }
}
