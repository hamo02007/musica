package com.musiqa.app.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.palette.graphics.Palette
import com.musiqa.app.player.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs

/**
 * يستخرج أكثر 3 ألوان هيمنة في غلاف ما يُشغَّل الآن (حسب عدد البكسلات في Palette).
 * لا يعمل إطلاقًا إلا إذا فعّل المستخدم «ألوان من غلاف الأغنية».
 */
object ArtTheme {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _colors = MutableStateFlow<List<Int>>(emptyList())
    val colors: StateFlow<List<Int>> = _colors.asStateFlow()
    private val cache = HashMap<String, List<Int>>()
    @Volatile private var bound = false

    fun bind(ctx: Context) {
        if (bound) return
        bound = true
        val app = ctx.applicationContext
        scope.launch {
            combine(
                Player.state.map { it.current }.distinctUntilChanged { a, b -> a?.key == b?.key },
                Store.settings.map { it.artTheme }.distinctUntilChanged(),
            ) { t, on -> t to on }.collectLatest { (t, on) ->
                if (!on || t == null) { _colors.value = emptyList(); return@collectLatest }
                val k = t.art.key
                val got = cache[k] ?: runCatching { extract(app, t) }.getOrNull().orEmpty().also {
                    if (it.isNotEmpty()) { if (cache.size > 40) cache.clear(); cache[k] = it }
                }
                _colors.value = got
            }
        }
    }

    private fun extract(ctx: Context, t: Track): List<Int> {
        val b = load(ctx, t.art, 160) ?: return emptyList()
        val p = Palette.from(b).maximumColorCount(16).generate()
        val out = ArrayList<Int>(3)
        for (sw in p.swatches.sortedByDescending { it.population }) {
            val c = sw.rgb
            if (out.none { dist(it, c) < 70 }) out += c
            if (out.size == 3) break
        }
        return out
    }

    private fun dist(a: Int, b: Int): Int =
        abs(Color.red(a) - Color.red(b)) + abs(Color.green(a) - Color.green(b)) + abs(Color.blue(a) - Color.blue(b))

    private fun load(ctx: Context, a: ArtRef, px: Int): Bitmap? {
        val b: Bitmap? = when (a) {
            is ArtRef.AlbumArt -> {
                val cr = ctx.contentResolver
                if (Build.VERSION.SDK_INT >= 29) {
                    runCatching { cr.loadThumbnail(ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, a.albumId), Size(px, px), null) }.getOrNull()
                        ?: a.songUri?.let { u -> runCatching { cr.loadThumbnail(u, Size(px, px), null) }.getOrNull() }
                } else {
                    runCatching {
                        cr.openInputStream(Uri.parse("content://media/external/audio/albumart/${a.albumId}"))?.use { decode(it.readBytes(), px) }
                    }.getOrNull()
                }
            }
            is ArtRef.Url -> runCatching {
                val c = (URL(a.url).openConnection() as HttpURLConnection).apply { connectTimeout = 6000; readTimeout = 6000 }
                try {
                    if (c.responseCode in 200..299) c.inputStream.use { s -> s.readBytes().takeIf { it.size < 4_000_000 }?.let { decode(it, px) } } else null
                } finally { c.disconnect() }
            }.getOrNull()
            is ArtRef.Gen -> null
        }
        return b?.let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
    }

    private fun decode(bytes: ByteArray, px: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var s = 1
        while (o.outWidth / (s * 2) >= px && o.outHeight / (s * 2) >= px) s *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
    }
}
