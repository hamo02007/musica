package com.musiqa.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * إذاعات القرآن الكريم من واجهة mp3quran.net المفتوحة (إذاعة لكل قارئ)،
 * مع محطات إضافية من دليل Radio Browser بوسم quran.
 */
object QuranRepo {
    /** القرّاء المميّزون: الاسم المعروض وكلمات البحث في اسم الإذاعة. */
    val FEATURED = listOf(
        "ياسر الدوسري" to listOf("الدوسري"),
        "محمود خليل الحصري" to listOf("الحصري"),
        "عبدالباسط عبدالصمد" to listOf("عبدالباسط", "عبد الباسط"),
        "مشاري راشد العفاسي" to listOf("العفاسي", "مشاري"),
        "إسلام صبحي" to listOf("اسلام صبحي", "إسلام صبحي"),
    )

    private fun st(id: String, name: String, url: String, tags: List<String>) = Station(
        uuid = id, name = name, url = url, favicon = "", tags = tags, country = "", language = "arabic",
        codec = "MP3", bitrate = 0, votes = 0, clicks = 0, homepage = "https://mp3quran.net",
    )

    private fun cacheFile(ctx: Context, k: String) = File(File(ctx.cacheDir, "quran").apply { mkdirs() }, "$k.json")

    /** كل إذاعات mp3quran. */
    suspend fun mp3quran(ctx: Context): List<Station> = withContext(Dispatchers.IO) {
        val f = cacheFile(ctx, "mp3quran")
        val body = Net.get("https://mp3quran.net/api/v3/radios?language=ar", 10000)?.takeIf { it.isNotBlank() }
            ?.also { runCatching { f.writeText(it) } }
            ?: if (f.exists()) f.readText() else null
        if (body == null) return@withContext emptyList()
        runCatching {
            val a = JSONObject(body).getJSONArray("radios")
            (0 until a.length()).mapNotNull { i ->
                val o = a.getJSONObject(i)
                val url = o.optString("url")
                val name = o.optString("name").trim()
                if (url.isBlank() || name.isBlank()) null
                else st("mq:" + o.optString("id"), name, url, listOf("القرآن الكريم"))
            }
        }.getOrDefault(emptyList())
    }

    /** محطات القرآن من دليل Radio Browser. */
    suspend fun directory(ctx: Context): List<Station> = LangStations.fetch(ctx, "tag=quran", 60)

    /** المحطة المميزة لكل قارئ (أول إذاعة يطابق اسمها). */
    fun featured(all: List<Station>): List<Pair<String, Station>> = FEATURED.mapNotNull { (title, keys) ->
        val hit = all.firstOrNull { s -> keys.any { k -> normalizeAr(s.name).replace(" ", "").contains(normalizeAr(k).replace(" ", "")) } }
        hit?.let { title to it }
    }
}

/** محطات حسب اللغة والوسم (برامج وحوارات وبودكاست) من دليل Radio Browser. */
object LangStations {
    private val hosts = listOf("de1.api.radio-browser.info", "fi1.api.radio-browser.info", "de2.api.radio-browser.info")

    data class Cat(val title: String, val tag: String)

    val ARABIC = listOf(
        Cat("برامج وحوارات", "talk"), Cat("أخبار", "news"), Cat("بودكاست", "podcast"),
        Cat("دينية", "religious"), Cat("ثقافة", "culture"), Cat("رياضة", "sports"),
    )
    val ENGLISH = listOf(
        Cat("Talk", "talk"), Cat("News", "news"), Cat("Podcasts", "podcast"), Cat("Comedy", "comedy"),
        Cat("Business", "business"), Cat("Sports", "sports"), Cat("Technology", "technology"), Cat("Culture", "culture"),
    )

    suspend fun byLangTag(ctx: Context, lang: String, tag: String, limit: Int = 40) =
        fetch(ctx, "language=${Net.enc(lang)}&tag=${Net.enc(tag)}", limit)

    suspend fun fetch(ctx: Context, query: String, limit: Int): List<Station> = withContext(Dispatchers.IO) {
        val f = File(File(ctx.cacheDir, "radio").apply { mkdirs() }, "ls" + query.hashCode() + ".json")
        var body: String? = null
        for (h in hosts) {
            body = Net.get("https://$h/json/stations/search?$query&hidebroken=true&order=clickcount&reverse=true&limit=$limit")
            if (!body.isNullOrBlank()) break
        }
        if (!body.isNullOrBlank()) runCatching { f.writeText(body) } else if (f.exists()) body = f.readText()
        if (body.isNullOrBlank()) return@withContext emptyList()
        runCatching {
            val a = JSONArray(body)
            val seen = HashSet<String>()
            (0 until a.length()).mapNotNull { i ->
                val o = a.getJSONObject(i)
                val url = o.optString("url_resolved").ifBlank { o.optString("url") }
                val name = o.optString("name").trim()
                if (url.isBlank() || name.isBlank() || !seen.add(normalizeAr(name))) null
                else Station(
                    uuid = o.optString("stationuuid"), name = name, url = url, favicon = o.optString("favicon"),
                    tags = o.optString("tags").split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(6),
                    country = o.optString("country"), language = o.optString("language"), codec = o.optString("codec"),
                    bitrate = o.optInt("bitrate"), votes = o.optInt("votes"), clicks = o.optInt("clickcount"), homepage = o.optString("homepage"),
                )
            }
        }.getOrDefault(emptyList())
    }
}
