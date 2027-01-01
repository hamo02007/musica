package com.musiqa.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** ألوان مستخرجة من الغلاف: أربعة ألوان للخلفية الشبكية ولون مرساة للصفحات الممتدة. */
data class ArtColors(val c1: Color, val c2: Color, val c3: Color, val c4: Color, val anchor: Color, val ink: Color)

object Art {
    /** مجموعات لونية للأغلفة المولّدة (للعناصر بلا صورة). */
    val PAL = listOf(
        listOf(0xFF1D4E89, 0xFFF1A208, 0xFF0B132B), listOf(0xFF7A1F3D, 0xFFF4B6C2, 0xFF1A0A12),
        listOf(0xFF0E7C86, 0xFFC7F0DB, 0xFF05262B), listOf(0xFFE76F51, 0xFFF4A261, 0xFF264653),
        listOf(0xFF3D405B, 0xFFE07A5F, 0xFF1B1C2E), listOf(0xFF2B2D42, 0xFF8D99AE, 0xFF0D0E16),
        listOf(0xFFFFB703, 0xFFFB8500, 0xFF1F2A30), listOf(0xFF22223B, 0xFFC9ADA7, 0xFF0B0B16),
        listOf(0xFFBC6C25, 0xFFFEFAE0, 0xFF3A2410), listOf(0xFF386641, 0xFFA7C957, 0xFF0F1F12),
        listOf(0xFF5C2A9D, 0xFFF7B2D9, 0xFF160A2B), listOf(0xFF0B3C5D, 0xFFD9B310, 0xFF07172A),
    ).map { l -> l.map { Color(it) } }

    fun pal(seed: Int) = PAL[((seed % PAL.size) + PAL.size) % PAL.size]

    private val maxKb = (Runtime.getRuntime().maxMemory() / 1024 / 10).toInt()
    private val cache = object : LruCache<String, Bitmap>(maxKb) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }
    private val missing = HashSet<String>()
    private val colorCache = LruCache<String, ArtColors>(100)
    private val gate = Semaphore(3)

    fun cached(ref: ArtRef, px: Int): Bitmap? = cache.get(ref.key + "@" + bucket(px))
    fun isMissing(ref: ArtRef): Boolean = synchronized(missing) { ref.key in missing }

    private fun bucket(px: Int) = when {
        px <= 96 -> 96
        px <= 192 -> 192
        px <= 384 -> 384
        else -> 720
    }

    suspend fun load(ctx: Context, ref: ArtRef, px: Int): Bitmap? {
        if (ref is ArtRef.Gen) return null
        val b = bucket(px)
        val k = ref.key + "@" + b
        cache.get(k)?.let { return it }
        if (isMissing(ref)) return null
        return withContext(Dispatchers.IO) {
            gate.withPermit {
                cache.get(k)?.let { return@withPermit it }
                val bmp = runCatching {
                    when (ref) {
                        is ArtRef.AlbumArt -> loadAlbum(ctx, ref, b)
                        is ArtRef.Url -> loadUrl(ctx, ref.url, b)
                        is ArtRef.Gen -> null
                    }
                }.getOrNull()
                if (bmp != null) cache.put(k, bmp) else synchronized(missing) { missing += ref.key }
                bmp
            }
        }
    }

    private fun loadAlbum(ctx: Context, ref: ArtRef.AlbumArt, px: Int): Bitmap? {
        val cr = ctx.contentResolver
        if (Build.VERSION.SDK_INT >= 29) {
            val albumUri = android.content.ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, ref.albumId)
            runCatching { return cr.loadThumbnail(albumUri, Size(px, px), null) }
            ref.songUri?.let { u -> runCatching { return cr.loadThumbnail(u, Size(px, px), null) } }
        } else {
            val u = android.content.ContentUris.withAppendedId(android.net.Uri.parse("content://media/external/audio/albumart"), ref.albumId)
            runCatching {
                cr.openInputStream(u)?.use { ins ->
                    val bytes = ins.readBytes()
                    decodeSampled(bytes, px)?.let { return it }
                }
            }
        }
        val su = ref.songUri ?: return null
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(ctx, su)
            mmr.embeddedPicture?.let { decodeSampled(it, px) }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun loadUrl(ctx: Context, url: String, px: Int): Bitmap? {
        if (!url.startsWith("http")) return null
        val dir = File(ctx.cacheDir, "img").apply { mkdirs() }
        val f = File(dir, sha1(url))
        val bytes = if (f.exists() && f.length() > 0) f.readBytes() else {
            val c = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000; readTimeout = 8000; instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Musiqa/1.0 (Android)")
            }
            try {
                if (c.responseCode !in 200..299) return null
                val len = c.contentLength
                if (len > 2_500_000) return null
                val b = c.inputStream.use { it.readBytes() }
                if (b.size > 2_500_000) return null
                f.writeBytes(b)
                b
            } finally {
                c.disconnect()
            }
        }
        return decodeSampled(bytes, px)
    }

    private fun decodeSampled(bytes: ByteArray, px: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outWidth <= 0) return null
        var s = 1
        while (o.outWidth / (s * 2) >= px && o.outHeight / (s * 2) >= px) s *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = s; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o2) ?: return null
        val side = minOf(bmp.width, bmp.height)
        val sq = if (bmp.width != bmp.height) Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side) else bmp
        return if (side > px * 1.5f) Bitmap.createScaledBitmap(sq, px, px, true) else sq
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    // ---------- الألوان ----------
    fun colorsCached(ref: ArtRef): ArtColors? = colorCache.get(ref.key)

    suspend fun colors(ctx: Context, ref: ArtRef): ArtColors {
        colorCache.get(ref.key)?.let { return it }
        val bmp = load(ctx, ref, 96)
        val res = if (bmp == null) genColors(ref.seed) else withContext(Dispatchers.Default) {
            val p = Palette.from(bmp).maximumColorCount(16).generate()
            val sw = listOfNotNull(p.vibrantSwatch, p.darkVibrantSwatch, p.mutedSwatch, p.darkMutedSwatch, p.lightVibrantSwatch, p.dominantSwatch)
            if (sw.isEmpty()) genColors(ref.seed) else {
                val cols = (sw.map { it.rgb } + sw.map { it.rgb }).take(4)
                val dom = p.dominantSwatch?.rgb ?: cols[0]
                ArtColors(
                    clampL(cols[0], .46f), clampL(cols[1], .40f), clampL(cols[2], .34f), clampL(cols[3], .28f),
                    anchor = clampL(dom, .30f), ink = inkOf(dom),
                )
            }
        }
        colorCache.put(ref.key, res)
        return res
    }

    fun genColors(seed: Int): ArtColors {
        val x = pal(seed)
        return ArtColors(
            clampC(x[0], .46f), clampC(x[1], .42f), clampC(x[2], .30f), clampC(x[0], .26f),
            anchor = clampC(x[0], .30f), ink = clampC(x[0], .22f),
        )
    }

    /** يقيد الإضاءة حتى يبقى النص الأبيض مقروءًا فوق الخلفية الشبكية. */
    private fun clampL(rgb: Int, maxL: Float): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(rgb, hsl)
        hsl[2] = hsl[2].coerceIn(.12f, maxL)
        hsl[1] = hsl[1].coerceAtMost(.85f)
        return Color(ColorUtils.HSLToColor(hsl))
    }

    private fun clampC(c: Color, maxL: Float): Color {
        val rgb = android.graphics.Color.argb(255, (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
        return clampL(rgb, maxL)
    }

    private fun inkOf(rgb: Int): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(rgb, hsl)
        hsl[2] = .2f
        return Color(ColorUtils.HSLToColor(hsl))
    }
}
