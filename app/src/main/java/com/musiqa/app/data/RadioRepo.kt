package com.musiqa.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

/**
 * محطات الراديو من دليل Radio Browser المفتوح (radio-browser.info).
 * الروابط تأتي من الدليل نفسه، ويُحفظ آخر رد في ذاكرة مؤقتة لعرضه بسرعة.
 */
object RadioRepo {
    private val hosts = listOf("de1.api.radio-browser.info", "fi1.api.radio-browser.info", "de2.api.radio-browser.info", "nl1.api.radio-browser.info")
    private var goodHost = 0

    /** الأنواع المعروضة في «محطات حسب النوع»: الاسم العربي ووسم الدليل. */
    val GENRES = listOf(
        "القرآن الكريم" to "quran", "أغاني عربية" to "arabic music", "طرب" to "tarab", "بوب" to "pop",
        "أخبار" to "news", "موسيقى كلاسيكية" to "classical", "جاز" to "jazz", "روك" to "rock",
        "هادئة" to "chillout", "إلكترونية" to "electronic", "رياضة" to "sports", "هيب هوب" to "hip-hop",
    )

    private fun parse(s: String): List<Station> {
        val a = JSONArray(s)
        val out = ArrayList<Station>(a.length())
        val seen = HashSet<String>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val url = o.optString("url_resolved").ifBlank { o.optString("url") }
            val name = o.optString("name").trim()
            if (url.isBlank() || name.isBlank()) continue
            if (!seen.add(normalizeAr(name))) continue
            out += Station(
                uuid = o.optString("stationuuid"), name = name, url = url,
                favicon = o.optString("favicon"),
                tags = o.optString("tags").split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(6),
                country = o.optString("country"), language = o.optString("language"),
                codec = o.optString("codec"), bitrate = o.optInt("bitrate"),
                votes = o.optInt("votes"), clicks = o.optInt("clickcount"), homepage = o.optString("homepage"),
            )
        }
        return out
    }

    private suspend fun fetch(ctx: Context, path: String, cacheKey: String): List<Station> = withContext(Dispatchers.IO) {
        val f = File(File(ctx.cacheDir, "radio").apply { mkdirs() }, cacheKey.hashCode().toString() + ".json")
        for (k in hosts.indices) {
            val h = hosts[(goodHost + k) % hosts.size]
            val body = Net.get("https://$h$path")
            if (!body.isNullOrBlank()) {
                val l = runCatching { parse(body) }.getOrNull()
                if (l != null) {
                    goodHost = (goodHost + k) % hosts.size
                    runCatching { f.writeText(body) }
                    return@withContext l
                }
            }
        }
        if (f.exists()) runCatching { parse(f.readText()) }.getOrDefault(emptyList()) else emptyList()
    }

    private const val Q = "hidebroken=true&order=clickcount&reverse=true"

    suspend fun local(ctx: Context, country: String, limit: Int = 30) =
        fetch(ctx, "/json/stations/search?countrycode=${Net.enc(country)}&$Q&limit=$limit", "local:$country:$limit")

    suspend fun arabic(ctx: Context, limit: Int = 30) =
        fetch(ctx, "/json/stations/search?language=arabic&$Q&limit=$limit", "arabic:$limit")

    suspend fun byTag(ctx: Context, tag: String, limit: Int = 40) =
        fetch(ctx, "/json/stations/search?tag=${Net.enc(tag)}&$Q&limit=$limit", "tag:$tag:$limit")

    suspend fun arabicTag(ctx: Context, tag: String, limit: Int = 20) =
        fetch(ctx, "/json/stations/search?language=arabic&tag=${Net.enc(tag)}&$Q&limit=$limit", "artag:$tag:$limit")

    suspend fun top(ctx: Context, limit: Int = 20) =
        fetch(ctx, "/json/stations/topclick/$limit?hidebroken=true", "top:$limit")

    suspend fun search(ctx: Context, q: String, limit: Int = 12) =
        fetch(ctx, "/json/stations/search?name=${Net.enc(q)}&$Q&limit=$limit", "q:$q")

    /** يبلّغ الدليل بأن المحطة شُغّلت (ممارسة يوصي بها الدليل). */
    suspend fun click(uuid: String) = withContext(Dispatchers.IO) {
        if (uuid.isBlank()) return@withContext
        runCatching { Net.get("https://${hosts[goodHost]}/json/url/$uuid", 4000) }
    }
}
