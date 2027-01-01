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
import androidx.core.graphics.ColorUtils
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
 * هوية الغلاف على طريقة Apple Music: لا دمج للألوان، بل قراءة لدور كل لون في الغلاف.
 *  - [0] الأرضية: اللون المسيطر على حواف الغلاف (الجو العام).
 *  - [1] اللون الأساسي: أبرز لون له حضور ويتباين مع الأرضية (توقيع الغلاف).
 *  - [2] الثانوي و[3] الثالث: ألوان مساندة من الغلاف نفسه تتباين مع الأرضية.
 * لا يعمل إلا إذا فعّل المستخدم «هوية الغلاف».
 */
object ArtTheme {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _colors = MutableStateFlow<List<Int>>(emptyList())
    /** [أرضية، أساسي، ثانوي، ثالث] أو قائمة فارغة. */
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
        val src = load(ctx, t.art, 160) ?: return emptyList()
        val b = Bitmap.createScaledBitmap(src, 64, 64, true)
        val bg = edgeColor(b)
        val p = Palette.from(b).maximumColorCount(24).clearFilters().generate()
        val total = p.swatches.sumOf { it.population }.coerceAtLeast(1)
        // مرشحو الألوان: لهم حضور حقيقي ويتباينون مع الأرضية
        val cands = p.swatches
            .filter { it.population * 100 / total >= 1 && ColorUtils.calculateContrast(it.rgb or OPAQUE, bg) >= 2.2 }
            .sortedByDescending { score(it.rgb, it.population, total, bg) }
        val out = ArrayList<Int>(4)
        out += bg
        for (sw in cands) {
            if (out.drop(1).none { dist(it, sw.rgb) < 60 }) out += sw.rgb or OPAQUE
            if (out.size == 4) break
        }
        // غلاف أحادي اللون: نكمل بدرجات من الأرضية نفسها كما تفعل أبل
        val light = ColorUtils.calculateLuminance(bg) > .5
        while (out.size < 4) out += ColorUtils.blendARGB(bg, if (light) Color.BLACK else Color.WHITE, if (out.size == 1) .85f else .6f)
        return out
    }

    /** أهمية اللون في هوية الغلاف: الحضور + الحيوية + البعد عن الأرضية. */
    private fun score(c: Int, pop: Int, total: Int, bg: Int): Double {
        val hsl = FloatArray(3); ColorUtils.colorToHSL(c, hsl)
        val presence = Math.sqrt(pop.toDouble() / total)
        val vivid = hsl[1] * (1f - abs(hsl[2] - .5f) * 1.4f).coerceAtLeast(.1f)
        val contrast = (ColorUtils.calculateContrast(c or OPAQUE, bg) / 21.0)
        return presence * 1.0 + vivid * .9 + contrast * .6
    }

    /** اللون المسيطر على إطار الغلاف (12% من كل حافة) بتجميع لوني بسيط. */
    private fun edgeColor(b: Bitmap): Int {
        val w = b.width; val h = b.height; val m = (w * .12f).toInt().coerceAtLeast(2)
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        val cnt = HashMap<Int, IntArray>()
        for (y in 0 until h) for (x in 0 until w) {
            if (x in m until w - m && y in m until h - m) continue
            val c = px[y * w + x]
            val key = ((Color.red(c) shr 4) shl 8) or ((Color.green(c) shr 4) shl 4) or (Color.blue(c) shr 4)
            val a = cnt.getOrPut(key) { IntArray(4) }
            a[0]++; a[1] += Color.red(c); a[2] += Color.green(c); a[3] += Color.blue(c)
        }
        val best = cnt.values.maxByOrNull { it[0] } ?: return Color.BLACK
        return Color.rgb(best[1] / best[0], best[2] / best[0], best[3] / best[0])
    }

    private const val OPAQUE = 0xFF000000.toInt()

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
