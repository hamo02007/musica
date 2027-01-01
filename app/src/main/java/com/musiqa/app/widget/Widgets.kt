package com.musiqa.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.palette.graphics.Palette
import com.musiqa.app.MainActivity
import com.musiqa.app.R
import com.musiqa.app.data.ArtRef
import com.musiqa.app.data.Store
import com.musiqa.app.data.Track
import com.musiqa.app.player.PlaybackService
import com.musiqa.app.player.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

/** «قيد التشغيل» صغير 2×2: الغلاف وزر التشغيل والعنوان. */
class NowPlayingSmall : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pr = goAsync(); Widgets.refresh(context) { pr.finish() }
    }
}

/** «قيد التشغيل» متوسط 4×2: الغلاف والعنوان وأزرار السابق/تشغيل/التالي. */
class NowPlayingMedium : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pr = goAsync(); Widgets.refresh(context) { pr.finish() }
    }
}

/** «قيد التشغيل» كبير 4×4: الحالي في الأعلى وشبكة «شغّلته مؤخرًا» أسفله. */
class NowPlayingLarge : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pr = goAsync(); Widgets.refresh(context) { pr.finish() }
    }
}

/** «شغّلته مؤخرًا» متوسط 4×2: أربعة ألبومات بعناوينها. */
class RecentMedium : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pr = goAsync(); Widgets.refresh(context) { pr.finish() }
    }
}

/** أزرار الودجت: تمر عبر جلسة الوسائط حتى تعمل خدمة التشغيل والإشعار كالمعتاد. */
class WidgetActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (Player.state.value.current == null) { Widgets.refresh(context); return }
        val app = context.applicationContext
        val pr = goAsync()
        val finished = AtomicBoolean(false)
        val finish = { if (finished.compareAndSet(false, true)) pr.finish() }
        val main = Handler(Looper.getMainLooper())
        main.postDelayed({ finish() }, 8000)
        val f = MediaController.Builder(app, SessionToken(app, ComponentName(app, PlaybackService::class.java))).buildAsync()
        f.addListener({
            try {
                val c = f.get()
                when (action) {
                    Widgets.ACT_TOGGLE -> if (c.playWhenReady) c.pause() else c.play()
                    Widgets.ACT_NEXT -> c.seekToNext()
                    Widgets.ACT_PREV -> c.seekToPrevious()
                }
            } catch (_: Exception) {
            } finally {
                main.postDelayed({ MediaController.releaseFuture(f) }, 1500)
                finish()
            }
        }, ContextCompat.getMainExecutor(app))
    }
}

object Widgets {
    const val ACT_TOGGLE = "com.musiqa.app.widget.TOGGLE"
    const val ACT_NEXT = "com.musiqa.app.widget.NEXT"
    const val ACT_PREV = "com.musiqa.app.widget.PREV"
    const val ACT_OPEN_NP = "com.musiqa.app.OPEN_NOW_PLAYING"
    const val ACT_OPEN_ALBUM = "com.musiqa.app.OPEN_ALBUM"
    const val EXTRA_ALBUM = "album_id"

    private val DARK = Color.rgb(28, 28, 30)
    private val NEUTRAL = Color.rgb(44, 44, 46)
    private val COVERS = intArrayOf(R.id.w_c0, R.id.w_c1, R.id.w_c2, R.id.w_c3, R.id.w_c4, R.id.w_c5, R.id.w_c6, R.id.w_c7)
    private val TITLES = intArrayOf(R.id.w_t0, R.id.w_t1, R.id.w_t2, R.id.w_t3)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** ذاكرة مؤقتة صغيرة للأغلفة (بالعدد) حتى لا نعيد فك الصور مع كل تحديث. */
    private val cache = LruCache<String, Bitmap>(14)
    @Volatile private var bound = false

    /** يربط الودجتس بحالة المشغل وسجل الاستماع: تتحدث فور تغيّر الأغنية أو حالة التشغيل. */
    fun bind(ctx: Context) {
        if (bound) return
        bound = true
        val app = ctx.applicationContext
        scope.launch {
            combine(
                Player.state.map { (it.current?.key ?: "") to it.playing }.distinctUntilChanged(),
                Store.recent,
            ) { a, b -> a to b.take(12) }
                .distinctUntilChanged()
                .collectLatest { runCatching { render(app) } }
        }
    }

    fun refresh(ctx: Context, done: (() -> Unit)? = null) {
        val app = ctx.applicationContext
        scope.launch {
            try { runCatching { render(app) } } finally { done?.invoke() }
        }
    }

    private fun ids(ctx: Context, m: AppWidgetManager, cls: Class<*>): IntArray =
        m.getAppWidgetIds(ComponentName(ctx, cls))

    private fun render(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx) ?: return
        val small = ids(ctx, m, NowPlayingSmall::class.java)
        val medium = ids(ctx, m, NowPlayingMedium::class.java)
        val large = ids(ctx, m, NowPlayingLarge::class.java)
        val recent = ids(ctx, m, RecentMedium::class.java)
        // لا عمل إطلاقًا إذا لم يضف المستخدم أي ودجت
        if (small.isEmpty() && medium.isEmpty() && large.isEmpty() && recent.isEmpty()) return

        val st = Player.state.value
        val t = st.current
        val needNp = small.isNotEmpty() || medium.isNotEmpty() || large.isNotEmpty()
        val art = if (t != null && needNp) trackArt(ctx, t, 320) else null
        val tint = tintOf(art)

        if (small.isNotEmpty()) m.updateAppWidget(small, nowPlaying(ctx, R.layout.widget_np_small, t, st.playing, art, tint, 168, false))
        if (medium.isNotEmpty()) m.updateAppWidget(medium, nowPlaying(ctx, R.layout.widget_np_medium, t, st.playing, art, tint, 320, true))

        val albums = if (large.isNotEmpty() || recent.isNotEmpty()) recentAlbums(ctx, 8) else emptyList()
        if (large.isNotEmpty()) {
            val v = nowPlaying(ctx, R.layout.widget_np_large, t, st.playing, art, tint, 200, true)
            fillCovers(ctx, v, albums, 8, false)
            m.updateAppWidget(large, v)
        }
        if (recent.isNotEmpty()) {
            val v = RemoteViews(ctx.packageName, R.layout.widget_recent_medium)
            v.setInt(R.id.w_tint, "setColorFilter", DARK)
            v.setOnClickPendingIntent(R.id.w_root, activity(ctx, ACT_OPEN_NP, null, 2))
            fillCovers(ctx, v, albums, 4, true)
            m.updateAppWidget(recent, v)
        }
    }

    private fun nowPlaying(
        ctx: Context, layout: Int, t: Track?, playing: Boolean, art: Bitmap?, tint: Int, artPx: Int, controls: Boolean,
    ): RemoteViews {
        val v = RemoteViews(ctx.packageName, layout)
        v.setInt(R.id.w_tint, "setColorFilter", tint)
        val open = activity(ctx, ACT_OPEN_NP, null, 1)
        v.setOnClickPendingIntent(R.id.w_root, open)
        if (t == null) {
            v.setTextViewText(R.id.w_title, ctx.getString(R.string.w_empty_title))
            v.setTextViewText(R.id.w_artist, ctx.getString(R.string.w_empty_sub))
            v.setImageViewResource(R.id.w_art, R.drawable.w_art_ph)
        } else {
            v.setTextViewText(R.id.w_title, t.title)
            v.setTextViewText(R.id.w_artist, t.artist)
            if (art != null) v.setImageViewBitmap(R.id.w_art, rounded(art, artPx, artPx * 0.09f))
            else v.setImageViewResource(R.id.w_art, R.drawable.w_art_ph)
        }
        v.setImageViewResource(R.id.w_toggle, if (playing) R.drawable.w_pause else R.drawable.w_play)
        v.setContentDescription(R.id.w_toggle, if (playing) "إيقاف مؤقت" else "تشغيل")
        v.setOnClickPendingIntent(R.id.w_toggle, if (t == null) open else action(ctx, ACT_TOGGLE, 11))
        if (controls) {
            v.setOnClickPendingIntent(R.id.w_next, if (t == null) open else action(ctx, ACT_NEXT, 12))
            v.setOnClickPendingIntent(R.id.w_prev, if (t == null) open else action(ctx, ACT_PREV, 13))
        }
        return v
    }

    private fun fillCovers(ctx: Context, v: RemoteViews, albums: List<RA>, n: Int, titles: Boolean) {
        for (i in 0 until n) {
            val a = albums.getOrNull(i)
            val id = COVERS[i]
            if (a == null) {
                v.setImageViewResource(id, R.drawable.w_art_ph)
                v.setOnClickPendingIntent(id, activity(ctx, ACT_OPEN_NP, null, 3))
                if (titles) v.setTextViewText(TITLES[i], "")
                continue
            }
            val b = albumArt(ctx, a.id, null, 160)
            if (b != null) v.setImageViewBitmap(id, rounded(b, 160, 14f)) else v.setImageViewResource(id, R.drawable.w_art_ph)
            v.setContentDescription(id, a.title)
            v.setOnClickPendingIntent(id, activity(ctx, ACT_OPEN_ALBUM, a.id, 100 + i))
            if (titles) v.setTextViewText(TITLES[i], a.title)
        }
    }

    // ---------- النوايا ----------
    private fun activity(ctx: Context, action: String, albumId: Long?, code: Int): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (albumId != null) {
            i.putExtra(EXTRA_ALBUM, albumId)
            i.data = Uri.parse("musiqa://album/$albumId")
        }
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun action(ctx: Context, a: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, code, Intent(ctx, WidgetActions::class.java).setAction(a),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    // ---------- «شغّلته مؤخرًا» ----------
    private class RA(val id: Long, val title: String)

    private fun recentAlbums(ctx: Context, n: Int): List<RA> {
        val ids = Store.recent.value.filter { it.startsWith("al:") }
            .mapNotNull { it.removePrefix("al:").toLongOrNull() }.distinct().take(n)
        if (ids.isEmpty()) return emptyList()
        val map = HashMap<Long, RA>()
        runCatching {
            ctx.contentResolver.query(
                MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Audio.Albums._ID, MediaStore.Audio.Albums.ALBUM),
                "${MediaStore.Audio.Albums._ID} IN (${ids.joinToString(",")})", null, null,
            )?.use { c -> while (c.moveToNext()) { val id = c.getLong(0); map[id] = RA(id, c.getString(1) ?: "") } }
        }
        return ids.mapNotNull { map[it] }
    }

    // ---------- الأغلفة ----------
    private fun trackArt(ctx: Context, t: Track, px: Int): Bitmap? = when (val a = t.art) {
        is ArtRef.AlbumArt -> albumArt(ctx, a.albumId, a.songUri, px)
        is ArtRef.Url -> cached("u:${a.url}:$px") { urlArt(a.url, px) }
        is ArtRef.Gen -> null
    }

    private fun cached(k: String, f: () -> Bitmap?): Bitmap? {
        cache.get(k)?.let { return it }
        val b = runCatching(f).getOrNull()?.let { soft(it) } ?: return null
        cache.put(k, b)
        return b
    }

    private fun albumArt(ctx: Context, id: Long, songUri: Uri?, px: Int): Bitmap? = cached("al:$id:$px") {
        val cr = ctx.contentResolver
        if (Build.VERSION.SDK_INT >= 29) {
            runCatching { cr.loadThumbnail(ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, id), Size(px, px), null) }.getOrNull()
                ?: songUri?.let { u -> runCatching { cr.loadThumbnail(u, Size(px, px), null) }.getOrNull() }
        } else {
            cr.openInputStream(Uri.parse("content://media/external/audio/albumart/$id"))?.use { decode(it.readBytes(), px) }
        }
    }

    private fun urlArt(url: String, px: Int): Bitmap? {
        val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 6000; readTimeout = 6000 }
        return try {
            if (c.responseCode !in 200..299) null
            else c.inputStream.use { s -> s.readBytes().takeIf { it.size < 4_000_000 }?.let { decode(it, px) } }
        } finally {
            c.disconnect()
        }
    }

    private fun decode(bytes: ByteArray, px: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var s = 1
        while (o.outWidth / (s * 2) >= px && o.outHeight / (s * 2) >= px) s *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
    }

    private fun soft(b: Bitmap): Bitmap =
        if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b

    /** قص مربع من المنتصف ثم زوايا دائرية، لأن RemoteViews لا تقص الصور على الأنظمة القديمة. */
    private fun rounded(src: Bitmap, px: Int, r: Float): Bitmap {
        val side = minOf(src.width, src.height)
        val sq = if (src.width == src.height) src else Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val s = if (sq.width == px) sq else Bitmap.createScaledBitmap(sq, px, px, true)
        val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { shader = BitmapShader(s, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        Canvas(out).drawRoundRect(RectF(0f, 0f, px.toFloat(), px.toFloat()), r, r, p)
        return out
    }

    /** لون الخلفية من الغلاف (مثل ودجت Apple Music)، مع تعتيمه حتى يبقى النص الأبيض بتباين 4.5:1 على الأقل. */
    private fun tintOf(b: Bitmap?): Int {
        if (b == null) return NEUTRAL
        val p = runCatching { Palette.from(b).maximumColorCount(12).generate() }.getOrNull() ?: return NEUTRAL
        var c = p.getDarkVibrantColor(p.getDominantColor(NEUTRAL))
        var i = 0
        while (Color.luminance(c) > 0.18f && i < 10) { c = ColorUtils.blendARGB(c, Color.BLACK, 0.2f); i++ }
        return c or 0xFF000000.toInt()
    }
}
