package com.musiqa.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * الكلمات المتزامنة من LRCLIB (lrclib.net)، وهي قاعدة كلمات مفتوحة.
 * تُحفظ النتيجة على الجهاز، وتظهر بعد ذلك بلا اتصال.
 */
object LyricsRepo {
    sealed interface Result {
        data class Found(val lyrics: Lyrics) : Result
        data object None : Result
        data object Offline : Result
        data object Instrumental : Result
    }

    private val mem = HashMap<Long, Result>()

    fun cachedText(ctx: Context, songId: Long): String? {
        val f = File(File(ctx.filesDir, "lyrics"), "$songId.lrc")
        return if (f.exists()) runCatching { f.readText() }.getOrNull() else null
    }

    suspend fun get(ctx: Context, s: Song, online: Boolean): Result = withContext(Dispatchers.IO) {
        mem[s.id]?.let { return@withContext it }
        val dir = File(ctx.filesDir, "lyrics").apply { mkdirs() }
        val f = File(dir, "${s.id}.lrc")
        val none = File(dir, "${s.id}.none")
        if (f.exists()) {
            val r = Result.Found(parse(f.readText(), "lrclib"))
            mem[s.id] = r
            return@withContext r
        }
        if (none.exists() && System.currentTimeMillis() - none.lastModified() < 7L * 24 * 3600 * 1000) return@withContext Result.None
        if (!online || !Net.online(ctx)) return@withContext Result.Offline

        val dur = (s.durationMs / 1000).toInt()
        val artist = s.artist.takeIf { it != "فنان غير معروف" } ?: ""
        var body = Net.get(
            "https://lrclib.net/api/get?track_name=${Net.enc(s.title)}&artist_name=${Net.enc(artist)}" +
                "&album_name=${Net.enc(s.album)}&duration=$dur", 9000,
        )
        var obj: JSONObject? = body?.takeIf { it.isNotBlank() }?.let { runCatching { JSONObject(it) }.getOrNull() }
        if (obj == null && body != null) {
            body = Net.get("https://lrclib.net/api/search?track_name=${Net.enc(s.title)}&artist_name=${Net.enc(artist)}", 9000)
            val arr = body?.takeIf { it.isNotBlank() }?.let { runCatching { JSONArray(it) }.getOrNull() }
            if (arr != null) {
                var best: JSONObject? = null
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val d = o.optDouble("duration", 0.0)
                    if (dur > 0 && d > 0 && kotlin.math.abs(d - dur) > 4) continue
                    if (best == null || (o.optString("syncedLyrics").isNotBlank() && best.optString("syncedLyrics").isBlank())) best = o
                }
                obj = best
            }
        }
        if (body == null) return@withContext Result.Offline
        if (obj == null) {
            runCatching { none.writeText("") }
            return@withContext Result.None.also { mem[s.id] = it }
        }
        if (obj.optBoolean("instrumental")) return@withContext Result.Instrumental.also { mem[s.id] = it }
        val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
        val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
        val text = synced ?: plain
        if (text == null) {
            runCatching { none.writeText("") }
            return@withContext Result.None.also { mem[s.id] = it }
        }
        runCatching { f.writeText(text) }
        Result.Found(parse(text, "lrclib")).also { mem[s.id] = it }
    }

    private val TS = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

    fun parse(text: String, source: String): Lyrics {
        val out = ArrayList<LyricLine>()
        var anyTs = false
        text.lineSequence().forEach { raw ->
            val ms = TS.findAll(raw).toList()
            if (ms.isEmpty()) {
                val t = raw.trim()
                if (t.isNotEmpty() && !t.startsWith("[")) out += LyricLine(-1, t, isRtlText(t))
                return@forEach
            }
            anyTs = true
            val txt = raw.substring(ms.last().range.last + 1).trim()
            ms.forEach { m ->
                val mm = m.groupValues[1].toLong()
                val ss = m.groupValues[2].toLong()
                val fr = m.groupValues[3]
                val frac = when (fr.length) { 0 -> 0L; 1 -> fr.toLong() * 100; 2 -> fr.toLong() * 10; else -> fr.take(3).toLong() }
                out += LyricLine(mm * 60000 + ss * 1000 + frac, txt, isRtlText(txt))
            }
        }
        return if (anyTs) {
            Lyrics(out.filter { it.timeMs >= 0 }.sortedBy { it.timeMs }, true, source)
        } else {
            Lyrics(out, false, source)
        }
    }

    /** بحث داخل الكلمات المحفوظة على الجهاز. */
    fun searchCached(ctx: Context, lib: Library, q: String, limit: Int = 6): List<Pair<Song, String>> {
        val dir = File(ctx.filesDir, "lyrics")
        val files = dir.listFiles { f -> f.name.endsWith(".lrc") } ?: return emptyList()
        val nq = normalizeAr(q)
        val out = ArrayList<Pair<Song, String>>()
        for (f in files) {
            val id = f.name.removeSuffix(".lrc").toLongOrNull() ?: continue
            val s = lib.song(id) ?: continue
            val line = runCatching { f.readLines() }.getOrDefault(emptyList())
                .map { it.replace(TS, "").trim() }
                .firstOrNull { normalizeAr(it).contains(nq) } ?: continue
            out += s to line
            if (out.size >= limit) break
        }
        return out
    }
}
