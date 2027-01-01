package com.musiqa.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.Song
import com.musiqa.app.data.Store
import com.musiqa.app.data.normalizeAr
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.ArtImage
import com.musiqa.app.ui.components.EmptyState
import com.musiqa.app.ui.components.Ic
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.components.Page
import com.musiqa.app.ui.components.R6
import com.musiqa.app.ui.components.Txt
import com.musiqa.app.ui.components.art
import com.musiqa.app.ui.components.press
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.Haptics
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalDims
import com.musiqa.app.ui.theme.T

/** دائرة الاختيار في وضع التحديد المتعدد. */
@Composable
fun CheckDot(on: Boolean) {
    val c = LocalColors.current
    Box(
        Modifier.size(24.dp).clip(CircleShape)
            .background(if (on) c.accent else Color.Transparent)
            .border(1.5.dp, if (on) c.accent else c.text3, CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (on) Ic(Icon.Check, Color.White, 14.dp, stroke = 3f) }
}

/** صف أغنية قابل للتحديد. */
@Composable
fun SelectSongRow(s: Song, on: Boolean, disabled: Boolean = false, onToggle: () -> Unit) {
    val c = LocalColors.current
    val d = LocalDims.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).press(s.title, 1f, enabled = !disabled) { onToggle() }
            .background(if (on) c.rowHl else Color.Transparent).padding(horizontal = d.e),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (disabled) Ic(Icon.Check, c.text3, 22.dp) else CheckDot(on)
        Spacer(Modifier.width(12.dp))
        ArtImage(s.art(), Modifier.size(44.dp), R6, 48.dp, Icon.Note)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Txt(s.title, T.body, if (disabled) c.text3 else c.text)
            Txt(if (disabled) "موجودة في القائمة" else s.artist, T.footnote, c.text2)
        }
    }
}

/** إضافة أغانٍ إلى قائمة تشغيل بالتحديد المتعدد، مع بحث و«تحديد الكل». */
@Composable
fun SongPickerPage(playlistId: String) {
    val ctx = LocalContext.current
    val c = LocalColors.current
    val d = LocalDims.current
    val lib by MediaRepo.lib.collectAsState()
    val pls by Store.playlists.collectAsState()
    val pl = pls.firstOrNull { it.id == playlistId }
    val sel = remember { mutableStateListOf<Long>() }
    var q by remember { mutableStateOf("") }
    val existing = pl?.songIds?.toSet() ?: emptySet()
    val nq = normalizeAr(q)
    val songs = if (nq.isEmpty()) lib.songs else lib.songs.filter { normalizeAr(it.title).contains(nq) || normalizeAr(it.artist).contains(nq) || normalizeAr(it.album).contains(nq) }
    val addable = songs.filter { it.id !in existing }

    Page("إضافة أغانٍ", null, back = true, topActions = {
        Box(
            Modifier.heightIn(min = 44.dp).press("إضافة ${sel.size}", .94f, enabled = sel.isNotEmpty() && pl != null) {
                Store.addToPlaylist(playlistId, sel.toList())
                Haptics.fire(ctx, Hap.Success)
                Ui.toast(Icon.Check, "أُضيفت ${sel.size} إلى «${pl?.name}»")
                Ui.pop()
            }.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) { Txt(if (sel.isEmpty()) "إضافة" else "إضافة (${sel.size})", T.headline, c.accent) }
    }) {
        item("t", "lt") {
            Column(Modifier.padding(horizontal = d.e, vertical = 4.dp)) {
                Txt("إضافة أغانٍ", T.largeTitle)
                if (pl != null) Txt("إلى «${pl.name}»", T.body, c.text2)
            }
        }
        item("search", "search") {
            Box(Modifier.padding(horizontal = d.e, vertical = 8.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(c.fill3).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (q.isEmpty()) Txt("ابحث في أغانيك", T.body, c.text3)
                BasicTextField(q, { q = it.take(60) }, singleLine = true, textStyle = T.body.copy(color = c.text), cursorBrush = SolidColor(c.accent), modifier = Modifier.fillMaxWidth())
            }
        }
        item("all", "all") {
            val allOn = addable.isNotEmpty() && addable.all { it.id in sel }
            Row(Modifier.fillMaxWidth().height(48.dp).press(if (allOn) "إلغاء تحديد الكل" else "تحديد الكل", 1f, Hap.Light) {
                if (allOn) sel.removeAll(addable.map { it.id }.toSet()) else addable.forEach { if (it.id !in sel) sel.add(it.id) }
            }.padding(horizontal = d.e), verticalAlignment = Alignment.CenterVertically) {
                CheckDot(allOn)
                Spacer(Modifier.width(12.dp))
                Txt(if (allOn) "إلغاء تحديد الكل" else "تحديد الكل (${addable.size})", T.body, c.accent)
            }
        }
        if (songs.isEmpty()) item("e", "empty") { EmptyState(Icon.Note, "لا أغاني", if (q.isBlank()) "لا توجد أغانٍ على الجهاز." else "لا نتائج لبحثك.") }
        items(songs, key = { it.id }, contentType = { "sel" }) { s ->
            val inPl = s.id in existing
            SelectSongRow(s, s.id in sel, disabled = inPl) { if (s.id in sel) sel.remove(s.id) else sel.add(s.id) }
        }
    }
}
