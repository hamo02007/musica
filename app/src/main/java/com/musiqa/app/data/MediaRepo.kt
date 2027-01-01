package com.musiqa.app.data

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class Library(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val scanned: Boolean = false,
    val permission: Boolean = false,
) {
    private val byId: Map<Long, Song> by lazy { songs.associateBy { it.id } }
    private val albumById: Map<Long, Album> by lazy { albums.associateBy { it.id } }
    private val artistByName: Map<String, Artist> by lazy { artists.associateBy { it.name } }
    fun song(id: Long) = byId[id]
    fun album(id: Long) = albumById[id]
    fun artist(name: String) = artistByName[name]
    val genres: List<String> by lazy {
        songs.mapNotNull { it.genre?.trim()?.takeIf { g -> g.isNotEmpty() } }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }
    }
}

/** يقرأ الأغاني من مكتبة الجهاز عبر MediaStore، ويعيد الفحص تلقائيًا عند تغيّرها. */
object MediaRepo {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _lib = MutableStateFlow(Library())
    val lib: StateFlow<Library> = _lib.asStateFlow()
    private var observer: ContentObserver? = null
    private var pending: Job? = null

    fun start(ctx: Context, hasPermission: Boolean) {
        val app = ctx.applicationContext
        if (!hasPermission) {
            _lib.value = Library(scanned = true, permission = false)
            return
        }
        rescan(app)
        if (observer == null) {
            observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    pending?.cancel()
                    pending = scope.launch { delay(1500); rescanNow(app) }
                }
            }
            runCatching {
                app.contentResolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer!!)
            }
        }
    }

    fun rescan(ctx: Context) {
        scope.launch { rescanNow(ctx.applicationContext) }
    }

    private fun rescanNow(ctx: Context) {
        val songs = runCatching { query(ctx) }.getOrElse { emptyList() }
        val albums = songs.groupBy { it.albumId }.map { (id, l) ->
            val sorted = l.sortedWith(compareBy<Song>({ discOf(it.track) }, { it.track % 1000 }, { it.title }))
            val artist = l.groupingBy { it.artist }.eachCount().maxByOrNull { it.value }?.key ?: "فنان غير معروف"
            Album(id, l.first().album, artist, l.maxOf { it.year }, sorted, l.maxOf { it.dateAdded })
        }.sortedBy { normalizeAr(it.title) }
        val artists = songs.groupBy { it.artist }.map { (name, l) ->
            Artist(name, l.sortedBy { normalizeAr(it.title) }, albums.filter { a -> a.artist == name })
        }.sortedBy { normalizeAr(it.name) }
        _lib.value = Library(songs.sortedBy { normalizeAr(it.title) }, albums, artists, scanned = true, permission = true)
    }

    private fun discOf(track: Int) = if (track >= 1000) track / 1000 else 0

    private fun query(ctx: Context): List<Song> {
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val cols = mutableListOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK, MediaStore.Audio.Media.YEAR, MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE, MediaStore.Audio.Media.SIZE,
        )
        if (Build.VERSION.SDK_INT >= 30) cols += MediaStore.Audio.Media.GENRE
        val out = ArrayList<Song>()
        ctx.contentResolver.query(
            uri, cols.toTypedArray(),
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 20000",
            null, null,
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iT = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iAr = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAl = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iAlId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val iD = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iTr = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val iY = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val iDa = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val iM = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val iS = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val iG = if (Build.VERSION.SDK_INT >= 30) c.getColumnIndex(MediaStore.Audio.Media.GENRE) else -1
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val artist = c.getString(iAr).cleanTag() ?: "فنان غير معروف"
                out += Song(
                    id = id,
                    title = c.getString(iT).cleanTag() ?: "بدون عنوان",
                    artist = artist,
                    album = c.getString(iAl).cleanTag() ?: "ألبوم غير معروف",
                    albumId = c.getLong(iAlId),
                    durationMs = c.getLong(iD),
                    track = c.getInt(iTr),
                    year = c.getInt(iY),
                    dateAdded = c.getLong(iDa),
                    uri = ContentUris.withAppendedId(uri, id),
                    genre = if (iG >= 0) c.getString(iG).cleanTag() else null,
                    mime = c.getString(iM),
                    sizeBytes = c.getLong(iS),
                )
            }
        }
        return out
    }

    private fun String?.cleanTag(): String? {
        val t = this?.trim() ?: return null
        if (t.isEmpty() || t == "<unknown>") return null
        return t
    }
}
