package com.musiqa.app.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.ArtRef
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.RadioRepo
import com.musiqa.app.data.Station
import com.musiqa.app.data.Store
import com.musiqa.app.data.Track
import com.musiqa.app.data.songsCount
import com.musiqa.app.player.Player
import com.musiqa.app.ui.Item
import com.musiqa.app.ui.Route
import com.musiqa.app.ui.Tab
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.AlbumCard
import com.musiqa.app.ui.components.ArtistCircle
import com.musiqa.app.ui.components.EmptyState
import com.musiqa.app.ui.components.HRow
import com.musiqa.app.ui.components.HeroCard
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.LargeTitle
import com.musiqa.app.ui.components.Page
import com.musiqa.app.ui.components.SectionHeader
import com.musiqa.app.ui.components.SquareCard
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.WideCard
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.T
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** بيانات الراديو المحمّلة مرة لكل جلسة. */
object RadioData {
    val local = MutableStateFlow<List<Station>?>(null)
    val top = MutableStateFlow<List<Station>?>(null)
    val arabic = MutableStateFlow<List<Station>?>(null)
    val talk = MutableStateFlow<List<Station>?>(null)
    private var loadedAt = 0L

    suspend fun load(ctx: Context, force: Boolean = false) {
        if (!force && System.currentTimeMillis() - loadedAt < 30 * 60 * 1000 && local.value != null) return
        loadedAt = System.currentTimeMillis()
        val country = Store.settings.value.radioCountry
        local.value = RadioRepo.local(ctx, country, 24)
        arabic.value = RadioRepo.arabic(ctx, 24)
        top.value = RadioRepo.top(ctx, 20)
        talk.value = RadioRepo.arabicTag(ctx, "news", 16)
    }
}

@Composable
fun <T> StateFlow<T>.watch(): T = collectAsState().value

@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val d = LocalDims.current
    val c = LocalColors.current
    val lib by MediaRepo.lib.collectAsState()
    val recent by Store.recent.collectAsState()
    val hidden by Store.hidden.collectAsState()
    val plays by Store.plays.collectAsState()
    val favs by Store.favs.collectAsState()
    val localSt = RadioData.local.watch()
    val state = rememberLazyListState()
    LaunchedEffect(Unit) { RadioData.load(ctx) }

    val heroW = if (d.tablet) 380.dp else (d.width - d.e * 2).coerceAtMost(334.dp)
    val heroH = heroW * (427f / 334f)
    val sq = if (d.tablet) d.cell(d.cols + 1) else 154.dp

    val heroes = remember(lib, plays, favs) {
        listOfNotNull(
            resolveList("daily", lib)?.takeIf { it.songs.isNotEmpty() }?.let { Triple("مختارات اليوم", it, "daily") },
            resolveList("fav", lib)?.takeIf { it.songs.isNotEmpty() }?.let { Triple("نجومك", it, "fav") },
            genreMixes(lib).firstOrNull()?.takeIf { it.songs.isNotEmpty() }?.let { Triple("نوعك المفضل", it, it.id) },
            resolveList("forgotten", lib)?.takeIf { it.songs.size >= 3 }?.let { Triple("تستحق العودة", it, "forgotten") },
            resolveList("top", lib)?.takeIf { it.songs.size >= 3 }?.let { Triple("في تكرار", it, "top") },
        )
    }
    val madeForYou = remember(lib, plays) { genreMixes(lib) + artistMixes(lib) }
    val releases = remember(lib, hidden) { newReleases(lib, hidden, 20) }

    Page("الرئيسية", Tab.Home, state = state) {
        item("lt", "lt") { LargeTitle("الرئيسية", state) { Ui.push(Route.SettingsR) } }
        if (lib.scanned && lib.songs.isEmpty()) {
            item("empty", "empty") {
                if (!lib.permission) EmptyState(Icon.Folder, "اسمح بالوصول إلى الموسيقى", "يقرأ التطبيق الأغاني الموجودة على جهازك فقط، ولا يرفع أي ملف.", "السماح") { PermissionBridge.request() }
                else EmptyState(Icon.Note, "لا توجد أغانٍ على الجهاز", "انسخ ملفات الموسيقى إلى جهازك وستظهر هنا تلقائيًا. يمكنك الاستماع إلى الراديو الآن.", "افتح الراديو") { Ui.selectTab(Tab.Radio, ctx) }
            }
        }
        if (heroes.isNotEmpty()) {
            item("h-hero", "sh") { SectionHeader("مختارات لك", Modifier.padding(start = d.e, end = d.e, top = 8.dp, bottom = 12.dp)) }
            item("hero", "hrow") {
                HRow(heroes, key = { it.third }) { (kick, l, id) ->
                    HeroCard(kick, l.title, l.desc, l.art, heroW, heroH, null) { Ui.push(Route.PlaylistR(id)) }
                }
            }
        }
        val recentItems = recent.mapNotNull { k ->
            when {
                k.startsWith("al:") -> k.removePrefix("al:").toLongOrNull()?.let { lib.album(it) }?.takeIf { it.id !in hidden }?.let { Item.Al(it) }
                k.startsWith("st:") -> (localSt.orEmpty() + RadioData.top.value.orEmpty() + RadioData.arabic.value.orEmpty()).firstOrNull { it.uuid == k.removePrefix("st:") }?.let { Item.St(it) }
                k.startsWith("ar:") -> lib.artist(k.removePrefix("ar:"))?.let { Item.Ar(it) }
                else -> null
            }
        }.take(16)
        if (recentItems.isNotEmpty()) {
            item("h-rec", "sh") { SectionHeader("استمعت إليها مؤخرًا", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) { Ui.push(Route.SeeAll("recentPlayed", "استمعت إليها مؤخرًا")) } }
            item("rec", "hrow") {
                HRow(recentItems, key = { Ui.favKey(it) }) { it2 ->
                    when (it2) {
                        is Item.Al -> AlbumCard(it2.album, sq, { Ui.open(it2) })
                        is Item.Ar -> ArtistCircle(it2.artist, sq * .76f) { Ui.open(it2) }
                        is Item.St -> SquareCard(it2.station.name, "راديو", Track.of(it2.station).art, sq, it2, { Ui.open(it2) }, Icon.Radio)
                        else -> {}
                    }
                }
            }
        }
        if (!localSt.isNullOrEmpty()) {
            item("h-st", "sh") { SectionHeader("محطات لك", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) { Ui.selectTab(Tab.Radio, ctx) } }
            item("st", "hrow") {
                val w = if (d.tablet) 280.dp else 238.dp
                HRow(localSt.take(12), key = { it.uuid }) { st ->
                    WideCard(st.name, st.tags.take(2).joinToString(" · ").ifBlank { st.country }, Track.of(st).art, w, Item.St(st)) {
                        Player.playTrack(Track.of(st), st.name)
                    }
                }
            }
        }
        if (madeForYou.isNotEmpty()) {
            item("h-mfy", "sh") { SectionHeader("مُعدّة خصيصًا لك", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) }
            item("mfy", "hrow") {
                HRow(madeForYou, key = { it.id }) { l ->
                    SquareCard(l.title, songsCount(l.songs.size), l.art, sq, null, { Ui.push(Route.PlaylistR(l.id)) }, Icon.PList)
                }
            }
        }
        item("h-mood", "sh") { SectionHeader("اختر مزاجك", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) }
        item("mood", "hrow") {
            val moods = CATEGORIES.withIndex().filter { it.index in listOf(6, 7, 12, 3, 9, 10) }
            HRow(moods, key = { it.index }) { (i, cat) -> MoodTile(cat, if (d.tablet) 200.dp else 150.dp) { Ui.push(Route.SeeAll("cat:$i", cat.name)) } }
        }
        if (releases.isNotEmpty()) {
            item("h-rel", "sh") { SectionHeader("إصدارات جديدة لك", Modifier.padding(start = d.e, end = d.e, top = 32.dp, bottom = 12.dp)) { Ui.push(Route.SeeAll("releases", "إصدارات جديدة")) } }
            item("rel", "hrow") { HRow(releases, key = { it.id }) { a -> AlbumCard(a, sq, { Ui.push(Route.AlbumR(a.id)) }) } }
        }
        item("foot", "sp") { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
fun MoodTile(cat: Category, w: Dp, onClick: () -> Unit) {
    Box(
        Modifier.width(w).aspectRatio(16f / 10f).clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(cat.c1, cat.c2)))
            .press(cat.name, onClick = onClick)
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
        contentAlignment = Alignment.BottomStart,
    ) { Txt(cat.name, T.headline.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), Color.White, maxLines = 2) }
}

/** جسر طلب الإذن من شاشات Compose إلى النشاط. */
object PermissionBridge {
    var requester: (() -> Unit)? = null
    fun request() { requester?.invoke() }
}

