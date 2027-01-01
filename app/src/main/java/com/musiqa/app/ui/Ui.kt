package com.musiqa.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import com.musiqa.app.data.Album
import com.musiqa.app.data.Artist
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.Song
import com.musiqa.app.data.Station
import com.musiqa.app.data.Track
import com.musiqa.app.data.UserPlaylist
import com.musiqa.app.player.Player
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.Haptics

enum class Tab(val title: String, val icon: Icon, val iconF: Icon) {
    Home("الرئيسية", Icon.Home, Icon.HomeF),
    New("جديد", Icon.Grid, Icon.GridF),
    Radio("الراديو", Icon.Radio, Icon.RadioF),
    Podcast("بودكاست", Icon.Podcast, Icon.PodcastF),
    Library("المكتبة", Icon.Lib, Icon.LibF),
    Search("بحث", Icon.Search, Icon.Search),
}

/** الصفحات الفرعية داخل كل تبويب. */
sealed interface Route {
    data class AlbumR(val id: Long) : Route
    data class ArtistR(val name: String) : Route
    data class PlaylistR(val id: String) : Route
    data class SeeAll(val key: String, val title: String) : Route
    data class Stations(val title: String, val tag: String) : Route
    data class LibList(val kind: String) : Route
    /** جذر الإعدادات: الشريط والإيماءات والزجاج + الدخول لبقية الإعدادات. */
    data object SettingsR : Route
    /** اختيار متعدد لأغانٍ تُضاف إلى قائمة تشغيل. */
    data class PickSongs(val playlistId: String) : Route
    /** صفحة برنامج بودكاست. */
    data class ShowR(val id: String, val title: String, val author: String, val art: String, val feed: String) : Route
    /** فئة بودكاست أو نتائج بحث. */
    data class PodList(val title: String, val term: String, val country: String) : Route
    /** إذاعات القرآن الكريم. */
    data object QuranR : Route
}

sealed interface Item {
    data class S(val song: Song) : Item
    data class Al(val album: Album) : Item
    data class Ar(val artist: Artist) : Item
    data class St(val station: Station) : Item
    data class Pl(val pl: UserPlaylist) : Item
}

class CtxMenu(val item: Item, val bounds: Rect, val layer: GraphicsLayer?, val circle: Boolean, val inLibrary: Boolean, val viaLong: Boolean)
class HudMsg(val icon: Icon, val text: String, val id: Long = System.nanoTime())
class AlertReq(val title: String, val body: String, val confirm: String, val onConfirm: () -> Unit)
sealed interface SheetReq {
    data class AddTo(val songIds: List<Long>) : SheetReq
    data class StationInfo(val station: Station) : SheetReq
}

enum class NpMode { Cover, Lyrics, Queue }

/** مفتاح صفحة الإعدادات العامة (يُمرَّر عبر SeeAll حتى لا يتغير شكل Route). */
const val GENERAL_SETTINGS_KEY = "__settings_general"

object Ui {
    var tab by mutableStateOf(Tab.Home)
    val stacks = mutableStateMapOf<Tab, List<Route>>().apply { Tab.entries.forEach { put(it, emptyList()) } }
    val scrollTop = mutableStateMapOf<Tab, Int>()
    var pushDir by mutableIntStateOf(1)

    var chromeMin by mutableStateOf(false)
    var searchActive by mutableStateOf(false)
    var query by mutableStateOf("")

    /** موضع صفحات التبويبات أثناء السحب (رقم الصفحة + الكسر) ليتبعه مؤشر الشريط. */
    var pagerPos by mutableFloatStateOf(0f)
    var pagerMoving by mutableStateOf(false)

    var npOpen by mutableStateOf(false)
    var npMode by mutableStateOf(NpMode.Cover)
    var miniArt by mutableStateOf(Rect.Zero)
    var miniBar by mutableStateOf(Rect.Zero)
    var npP by mutableFloatStateOf(0f)

    var menu by mutableStateOf<CtxMenu?>(null)
    var hover by mutableIntStateOf(-1)
    val menuRects = HashMap<Int, Rect>()
    var hud by mutableStateOf<HudMsg?>(null)
    var alert by mutableStateOf<AlertReq?>(null)
    var sheet by mutableStateOf<SheetReq?>(null)

    val stack: List<Route> get() = stacks[tab] ?: emptyList()

    fun push(r: Route) {
        pushDir = 1
        stacks[tab] = (stacks[tab] ?: emptyList()) + r
        chromeMin = false
    }

    fun pop(): Boolean {
        val s = stacks[tab] ?: emptyList()
        if (s.isEmpty()) return false
        pushDir = -1
        stacks[tab] = s.dropLast(1)
        return true
    }

    fun selectTab(t: Tab, ctx: Context) {
        if (searchActive && t != Tab.Search) exitSearch()
        chromeMin = false
        if (tab == t) {
            if ((stacks[t] ?: emptyList()).isNotEmpty()) { pushDir = -1; stacks[t] = emptyList() }
            scrollTop[t] = (scrollTop[t] ?: 0) + 1
            return
        }
        pushDir = 0
        tab = t
        Haptics.fire(ctx, Hap.Light)
    }

    fun enterSearch(ctx: Context) {
        if (tab != Tab.Search) { pushDir = 0; tab = Tab.Search }
        stacks[Tab.Search] = emptyList()
        searchActive = true
        chromeMin = false
        Haptics.fire(ctx, Hap.Light)
    }

    fun exitSearch() {
        searchActive = false
        query = ""
    }

    fun back(): Boolean {
        val first = LookStore.look.value.tabs.first()
        when {
            alert != null -> alert = null
            menu != null -> menu = null
            sheet != null -> sheet = null
            npOpen && npMode != NpMode.Cover -> npMode = NpMode.Cover
            npOpen -> npOpen = false
            pop() -> {}
            searchActive -> exitSearch()
            tab != first -> { pushDir = 0; tab = first }
            else -> return false
        }
        return true
    }

    fun toast(icon: Icon, text: String) { hud = HudMsg(icon, text) }

    fun confirm(title: String, body: String, confirm: String, onConfirm: () -> Unit) {
        alert = AlertReq(title, body, confirm, onConfirm)
    }

    fun songsOf(item: Item): List<Song> = when (item) {
        is Item.S -> listOf(item.song)
        is Item.Al -> item.album.songs
        is Item.Ar -> item.artist.songs
        is Item.Pl -> item.pl.songIds.mapNotNull { MediaRepo.lib.value.song(it) }
        is Item.St -> emptyList()
    }

    fun tracksOf(item: Item): List<Track> = if (item is Item.St) listOf(Track.of(item.station)) else songsOf(item).map { Track.of(it) }

    fun favKey(item: Item): String = when (item) {
        is Item.S -> "s:${item.song.id}"
        is Item.Al -> "al:${item.album.id}"
        is Item.Ar -> "ar:${item.artist.name}"
        is Item.St -> "st:${item.station.uuid}"
        is Item.Pl -> "pl:${item.pl.id}"
    }

    fun share(ctx: Context, item: Item) {
        val i = Intent(Intent.ACTION_SEND)
        when (item) {
            is Item.S -> {
                i.type = item.song.mime ?: "audio/*"
                i.putExtra(Intent.EXTRA_STREAM, item.song.uri)
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            is Item.St -> {
                i.type = "text/plain"
                i.putExtra(Intent.EXTRA_TEXT, item.station.name + "\n" + item.station.homepage.ifBlank { item.station.url })
            }
            is Item.Al -> { i.type = "text/plain"; i.putExtra(Intent.EXTRA_TEXT, "${item.album.title} — ${item.album.artist}") }
            is Item.Ar -> { i.type = "text/plain"; i.putExtra(Intent.EXTRA_TEXT, item.artist.name) }
            is Item.Pl -> {
                i.type = "text/plain"
                i.putExtra(Intent.EXTRA_TEXT, item.pl.name + "\n" + songsOf(item).joinToString("\n") { "${it.title} — ${it.artist}" })
            }
        }
        runCatching { ctx.startActivity(Intent.createChooser(i, "مشاركة").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun shareText(ctx: Context, text: String) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        runCatching { ctx.startActivity(Intent.createChooser(i, "مشاركة").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun open(item: Item) {
        when (item) {
            is Item.S -> push(Route.AlbumR(item.song.albumId))
            is Item.Al -> push(Route.AlbumR(item.album.id))
            is Item.Ar -> push(Route.ArtistR(item.artist.name))
            is Item.Pl -> push(Route.PlaylistR(item.pl.id))
            is Item.St -> Player.playTrack(Track.of(item.station), item.station.name)
        }
    }
}
