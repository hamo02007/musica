package com.musiqa.app.data

import android.net.Uri

/** أغنية من مكتبة الجهاز (MediaStore). */
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val track: Int,
    val year: Int,
    val dateAdded: Long,
    val uri: Uri,
    val genre: String?,
    val mime: String?,
    val sizeBytes: Long,
)

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val year: Int,
    val songs: List<Song>,
    val dateAdded: Long,
) {
    val durationMs: Long get() = songs.sumOf { it.durationMs }
    val genre: String? get() = songs.firstNotNullOfOrNull { it.genre }
}

data class Artist(
    val name: String,
    val songs: List<Song>,
    val albums: List<Album>,
)

/** محطة راديو من دليل Radio Browser المفتوح. */
data class Station(
    val uuid: String,
    val name: String,
    val url: String,
    val favicon: String,
    val tags: List<String>,
    val country: String,
    val language: String,
    val codec: String,
    val bitrate: Int,
    val votes: Int,
    val clicks: Int,
    val homepage: String,
)

data class UserPlaylist(
    val id: String,
    val name: String,
    val songIds: List<Long>,
    val created: Long,
)

/** مرجع الغلاف: صورة الألبوم المضمنة، أو رابط، أو غلاف مولّد من بذرة. */
sealed interface ArtRef {
    val key: String
    val seed: Int

    data class AlbumArt(val albumId: Long, val songUri: Uri?) : ArtRef {
        override val key get() = "al:$albumId"
        override val seed get() = (albumId % 997).toInt()
    }

    data class Url(val url: String, override val seed: Int) : ArtRef {
        override val key get() = "u:$url"
    }

    data class Gen(override val seed: Int) : ArtRef {
        override val key get() = "g:$seed"
    }
}

/** عنصر قابل للتشغيل في قائمة الانتظار. */
data class Track(
    val key: String,
    val title: String,
    val artist: String,
    val album: String,
    val art: ArtRef,
    val mediaUri: String,
    val durationMs: Long,
    val song: Song? = null,
    val station: Station? = null,
) {
    val isLive: Boolean get() = station != null
    /** مفتاح فريد لكل ظهور داخل قائمة الانتظار (يسمح بتكرار الأغنية). */
    val uid: Long = nextUid()

    companion object {
        private var counter = 0L
        @Synchronized private fun nextUid(): Long = ++counter

        fun of(s: Song) = Track(
            key = "s:${s.id}", title = s.title, artist = s.artist, album = s.album,
            art = ArtRef.AlbumArt(s.albumId, s.uri), mediaUri = s.uri.toString(),
            durationMs = s.durationMs, song = s,
        )

        fun of(st: Station) = Track(
            key = "st:${st.uuid}", title = st.name,
            artist = st.tags.take(2).joinToString(" · ").ifBlank { st.country },
            album = "", art = if (st.favicon.isNotBlank()) ArtRef.Url(st.favicon, st.name.hashCode() and 0xffff) else ArtRef.Gen(st.name.hashCode() and 0xffff),
            mediaUri = st.url, durationMs = 0, station = st,
        )
    }
}

data class LyricLine(val timeMs: Long, val text: String, val rtl: Boolean)

data class Lyrics(val lines: List<LyricLine>, val synced: Boolean, val source: String)

/** تطبيع عربي للبحث: توحيد الألف والتاء المربوطة والياء وحذف التشكيل. */
fun normalizeAr(s: String): String {
    val sb = StringBuilder(s.length)
    for (c in s.lowercase()) {
        when (c) {
            'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
            'ة' -> sb.append('ه')
            'ى' -> sb.append('ي')
            'ؤ' -> sb.append('و')
            'ئ' -> sb.append('ي')
            'ـ' -> {}
            in '\u064B'..'\u065F', '\u0670' -> {}
            else -> sb.append(c)
        }
    }
    return sb.toString().trim()
}

fun isRtlText(s: String): Boolean {
    for (c in s) {
        val d = Character.getDirectionality(c)
        if (d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT) return true
        if (d == Character.DIRECTIONALITY_LEFT_TO_RIGHT) return false
    }
    return true
}

fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(java.util.Locale.US, h, m, sec) else "%d:%02d".format(java.util.Locale.US, m, sec)
}

fun fmtTotal(ms: Long): String {
    val min = (ms / 60000).toInt()
    return if (min >= 60) "${min / 60} ساعة ${min % 60} دقيقة" else "$min دقيقة"
}

fun songsCount(n: Int): String = when {
    n == 1 -> "أغنية واحدة"
    n == 2 -> "أغنيتان"
    n in 3..10 -> "$n أغانٍ"
    else -> "$n أغنية"
}
