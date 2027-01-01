package com.musiqa.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.Album
import com.musiqa.app.data.ArtRef
import com.musiqa.app.data.Artist
import com.musiqa.app.data.Song
import com.musiqa.app.data.Station
import com.musiqa.app.data.Track
import com.musiqa.app.data.fmtTime
import com.musiqa.app.player.Player
import com.musiqa.app.ui.Item
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.T

val R6 = RoundedCornerShape(6.dp)
val R8 = RoundedCornerShape(8.dp)
val R10 = RoundedCornerShape(10.dp)
val R12 = RoundedCornerShape(12.dp)

fun Song.art(): ArtRef = ArtRef.AlbumArt(albumId, uri)
fun Album.art(): ArtRef = ArtRef.AlbumArt(id, songs.firstOrNull()?.uri)
fun Artist.art(): ArtRef = albums.firstOrNull()?.art() ?: ArtRef.Gen(name.hashCode() and 0xffff)

@Composable
fun currentKey(): String? {
    val s by Player.state.collectAsState()
    return s.current?.key
}

@Composable
fun isPlaying(): Boolean {
    val s by Player.state.collectAsState()
    return s.playing
}

/** صف أفقي من البطاقات بهامش الصفحة وفاصل 12. */
@Composable
fun <T> HRow(items: List<T>, key: (T) -> Any, gap: Dp = 12.dp, card: @Composable (T) -> Unit) {
    val d = LocalDims.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = d.e),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        items(items, key = key) { card(it) }
    }
}

/** شبكة داخل LazyColumn: تقسيم العناصر إلى صفوف بعدد أعمدة. */
fun <T> LazyListScope.grid(keyPrefix: String, items: List<T>, cols: Int, hGap: Dp, vGap: Dp, e: Dp, key: (T) -> Any, cell: @Composable (T) -> Unit) {
    val rows = items.chunked(cols)
    rows.forEachIndexed { ri, row ->
        item(key = "$keyPrefix:${key(row.first())}", contentType = "gridRow$cols") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = e).padding(bottom = if (ri < rows.lastIndex) vGap else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(hGap),
            ) {
                row.forEach { Box(Modifier.weight(1f)) { cell(it) } }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// ---------------- صف الأغنية ----------------
@Composable
fun SongRow(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    number: Int? = null,
    showArt: Boolean = true,
    subtitle: String? = null,
    rank: (@Composable () -> Unit)? = null,
    trailingMore: Boolean = true,
    sep: Boolean = true,
) {
    val c = LocalColors.current
    val d = LocalDims.current
    val cur = currentKey() == "s:${song.id}"
    val playing = isPlaying()
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp)
            .ctxTarget(Item.S(song), "${song.title}، ${song.artist}", row = true, onClick = onClick)
            .padding(start = d.e),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rank != null) rank()
        if (number != null) {
            Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                if (cur) EqBars(playing, c.accent) else Txt(number.toString(), T.body.copy(fontFamily = T.num.fontFamily), c.text2)
            }
            Spacer(Modifier.width(8.dp))
        }
        if (showArt) {
            Box {
                ArtImage(song.art(), Modifier.size(48.dp), R6, 48.dp, Icon.Note)
                if (cur && number == null) {
                    Box(Modifier.size(48.dp).clip(R6).background(Color.Black.copy(alpha = .42f)), contentAlignment = Alignment.Center) {
                        EqBars(playing, Color.White)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt(song.title, T.body, if (cur) c.accent else c.text)
                    Txt(subtitle ?: song.artist, T.footnote, c.text2)
                }
                if (trailingMore) MoreBtn(Item.S(song), c.text)
                else Spacer(Modifier.width(d.e))
            }
        }
    }
    if (sep) Box(Modifier.fillMaxWidth().padding(start = d.e + (if (showArt) 60.dp else 0.dp) + (if (number != null) 36.dp else 0.dp)).height(.5.dp).background(c.sep))
}

// ---------------- البطاقات ----------------
@Composable
fun AlbumCard(album: Album, size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier, fill: Boolean = false) {
    val c = LocalColors.current
    Column(modifier.then(if (fill) Modifier.fillMaxWidth() else Modifier.width(size))) {
        ArtImage(
            album.art(),
            (if (fill) Modifier.fillMaxWidth().aspectRatio(1f) else Modifier.size(size))
                .ctxTarget(Item.Al(album), "${album.title}، ${album.artist}", onClick = onClick),
            R10, size, Icon.Album,
        )
        Spacer(Modifier.height(6.dp))
        Txt(album.title, T.sub)
        Txt(album.artist, T.footnote, c.text2)
    }
}

@Composable
fun SquareCard(title: String, sub: String, art: ArtRef, size: Dp, item: Item?, onClick: () -> Unit, icon: Icon = Icon.Note, fill: Boolean = false) {
    val c = LocalColors.current
    Column(if (fill) Modifier.fillMaxWidth() else Modifier.width(size)) {
        val m = if (fill) Modifier.fillMaxWidth().aspectRatio(1f) else Modifier.size(size)
        ArtImage(art, if (item != null) m.ctxTarget(item, title, onClick = onClick) else m.press(title, onClick = onClick), R10, size, icon)
        Spacer(Modifier.height(6.dp))
        Txt(title, T.sub)
        Txt(sub, T.footnote, c.text2)
    }
}

@Composable
fun ArtistCircle(artist: Artist, size: Dp = 117.dp, onClick: () -> Unit) {
    Column(Modifier.width(size), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(size).ctxTarget(Item.Ar(artist), artist.name, circle = true, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            ArtImage(artist.art(), Modifier.size(size), CircleShape, size)
            Box(Modifier.size(size).clip(CircleShape).background(Color.Black.copy(alpha = .22f)), contentAlignment = Alignment.Center) {
                Txt(artist.name.take(1), T.title1.copy(fontSize = T.title1.fontSize * 1.3f), Color.White)
            }
        }
        Spacer(Modifier.height(8.dp))
        Txt(artist.name, T.sub.copy(fontSize = T.footnote.fontSize * 1.08f), align = TextAlign.Center)
    }
}

/** بطاقة Hero ‏334×427: كلمة تعريفية وعنوان ووصف فوق تدرج. */
@Composable
fun HeroCard(kicker: String, title: String, desc: String, art: ArtRef, w: Dp, h: Dp, item: Item?, onClick: () -> Unit) {
    val c = LocalColors.current
    Column(Modifier.width(w)) {
        Txt(kicker, T.caption2, c.text2)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier.size(w, h).then(if (item != null) Modifier.ctxTarget(item, title, onClick = onClick) else Modifier.press(title, onClick = onClick)),
        ) {
            ArtImage(art, Modifier.fillMaxSize(), R12, h, Icon.Note)
            Box(
                Modifier.fillMaxSize().clip(R12)
                    .background(Brush.verticalGradient(.55f to Color.Transparent, 1f to Color.Black.copy(alpha = .72f))),
            )
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Txt(title, T.title3.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), Color.White, maxLines = 2)
                Spacer(Modifier.height(4.dp))
                Txt(desc, T.footnote, Color.White.copy(alpha = .78f), maxLines = 2)
            }
        }
    }
}

/** بطاقة بث مباشر 330×350 بشارة «مباشر». */
@Composable
fun LiveCard(st: Station, w: Dp, h: Dp, onClick: () -> Unit, onInfo: () -> Unit) {
    val c = LocalColors.current
    val cur = currentKey() == "st:${st.uuid}"
    val playing = isPlaying()
    Column(Modifier.width(w)) {
        Box(Modifier.size(w, h).ctxTarget(Item.St(st), st.name, onClick = onClick)) {
            ArtImage(Track.of(st).art, Modifier.fillMaxSize(), R12, h, Icon.Radio)
            Box(Modifier.fillMaxSize().clip(R12).background(Brush.verticalGradient(.5f to Color.Transparent, 1f to Color.Black.copy(alpha = .75f))))
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.height(22.dp).clip(RoundedCornerShape(11.dp)).background(Color.Black.copy(alpha = .46f)).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(c.accent))
                    Spacer(Modifier.width(6.dp))
                    Txt("مباشر", T.caption2.copy(fontSize = T.tab.fontSize), Color.White)
                }
                Spacer(Modifier.weight(1f))
                if (cur) EqBars(playing, Color.White)
            }
            Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Txt(st.name, T.title2, Color.White, maxLines = 2)
                    Txt(st.tags.take(3).joinToString(" · ").ifBlank { st.country }, T.footnote, Color.White.copy(alpha = .78f))
                }
                RoundBtn(Icon.Info, "عن المحطة", Color.White, Color.White.copy(alpha = .18f), onClick = onInfo)
            }
        }
    }
}

/** بطاقة عريضة 238×134 لمحطة أو قائمة. */
@Composable
fun WideCard(title: String, sub: String, art: ArtRef, w: Dp, item: Item?, icon: Icon = Icon.Radio, onClick: () -> Unit) {
    val c = LocalColors.current
    Column(Modifier.width(w)) {
        val m = Modifier.size(w, w * (134f / 238f))
        ArtImage(art, if (item != null) m.ctxTarget(item, title, onClick = onClick) else m.press(title, onClick = onClick), R10, w, icon)
        Spacer(Modifier.height(6.dp))
        Txt(title, T.sub)
        Txt(sub, T.footnote, c.text2)
    }
}

/** لافتة 16:10 ‏334×209. */
@Composable
fun BannerCard(kicker: String, title: String, sub: String, art: ArtRef, w: Dp, item: Item?, onClick: () -> Unit) {
    val c = LocalColors.current
    Column(Modifier.width(w)) {
        Txt(kicker, T.caption2, c.accent)
        Txt(title, T.title3)
        Txt(sub, T.title3, c.text2)
        Spacer(Modifier.height(8.dp))
        val m = Modifier.size(w, w * .625f)
        ArtImage(art, if (item != null) m.ctxTarget(item, title, onClick = onClick) else m.press(title, onClick = onClick), R12, w, Icon.Album)
    }
}

/** صف محطة (للقوائم والنتائج). */
@Composable
fun StationRow(st: Station, onClick: () -> Unit) {
    val c = LocalColors.current
    val d = LocalDims.current
    val cur = currentKey() == "st:${st.uuid}"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).ctxTarget(Item.St(st), st.name, row = true, onClick = onClick).padding(start = d.e),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtImage(Track.of(st).art, Modifier.size(48.dp), R6, 48.dp, Icon.Radio)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Txt(st.name, T.body, if (cur) c.accent else c.text)
            Txt(listOf(st.country, st.tags.firstOrNull() ?: "").filter { it.isNotBlank() }.joinToString(" · "), T.footnote, c.text2)
        }
        MoreBtn(Item.St(st), c.text)
    }
}

@Suppress("unused") fun durationLabel(ms: Long) = fmtTime(ms)
