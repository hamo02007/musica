package com.musiqa.app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Xml
import com.musiqa.app.player.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/** برنامج بودكاست (من دليل Apple Podcasts المفتوح). */
data class Show(val id: String, val title: String, val author: String, val art: String, val feed: String, val genre: String = "")

data class Episode(
    val key: String,
    val title: String,
    val show: String,
    val showId: String,
    val art: String,
    val url: String,
    val durationMs: Long,
    val date: Long,
    val desc: String,
)

fun Episode.track(): Track = Track(
    key = key, title = title, artist = show, album = show,
    art = if (art.isNotBlank()) ArtRef.Url(art, show.hashCode() and 0xffff) else ArtRef.Gen(show.hashCode() and 0xffff),
    mediaUri = url, durationMs = durationMs,
)

/**
 * البودكاست: البحث والقوائم الأعلى من Apple Podcasts (iTunes Search API وقوائم RSS المفتوحة)،
 * والحلقات من موجز RSS الخاص بكل برنامج، ويُشغّل الصوت من مصدره مباشرة.
 */
object PodcastRepo {
    data class Cat(val title: String, val term: String)

    val AR = listOf(
        Cat("قصص وحكايات", "قصص"), Cat("دين وروحانيات", "اسلام"), Cat("تاريخ", "تاريخ"), Cat("تطوير الذات", "تطوير الذات"),
        Cat("تقنية", "تقنية"), Cat("أعمال ومال", "ريادة اعمال"), Cat("صحة ونفس", "علم النفس"), Cat("رياضة", "كرة القدم"),
        Cat("كوميديا", "كوميدي"), Cat("ثقافة وكتب", "كتب"), Cat("أخبار", "اخبار"),
    )
    val EN = listOf(
        Cat("True Crime", "true crime"), Cat("History", "history"), Cat("Technology", "technology"), Cat("Business", "business"),
        Cat("Comedy", "comedy"), Cat("Self-Improvement", "self improvement"), Cat("Science", "science"), Cat("News", "news"),
        Cat("Sports", "sports"), Cat("Health", "health"), Cat("Education", "learn english"),
    )

    private fun parseSearch(body: String): List<Show> = runCatching {
        val a = JSONObject(body).getJSONArray("results")
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val feed = o.optString("feedUrl")
            if (feed.isBlank()) null
            else Show(
                o.optLong("collectionId").toString(), o.optString("collectionName"), o.optString("artistName"),
                o.optString("artworkUrl600").ifBlank { o.optString("artworkUrl100") }, feed, o.optString("primaryGenreName"),
            )
        }
    }.getOrDefault(emptyList())

    private suspend fun cached(ctx: Context, key: String, url: String): String? = withContext(Dispatchers.IO) {
        val f = File(File(ctx.cacheDir, "pod").apply { mkdirs() }, key.hashCode().toString())
        val b = Net.get(url, 10000)
        if (!b.isNullOrBlank()) { runCatching { f.writeText(b) }; b } else if (f.exists()) f.readText() else null
    }

    suspend fun search(ctx: Context, term: String, country: String, limit: Int = 30): List<Show> {
        val b = cached(ctx, "s:$term:$country", "https://itunes.apple.com/search?media=podcast&entity=podcast&limit=$limit&country=$country&term=${Net.enc(term)}") ?: return emptyList()
        return parseSearch(b)
    }

    /** القائمة الأعلى في بلد (eg للعربية، us للإنجليزية)، ثم جلب روابط الموجز لها. */
    suspend fun top(ctx: Context, country: String, limit: Int = 25): List<Show> {
        val b = cached(ctx, "top:$country", "https://rss.applemarketingtools.com/api/v2/$country/podcasts/top/$limit/podcasts.json") ?: return emptyList()
        val ids = runCatching {
            val a = JSONObject(b).getJSONObject("feed").getJSONArray("results")
            (0 until a.length()).map { a.getJSONObject(it).optString("id") }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
        if (ids.isEmpty()) return emptyList()
        val lk = cached(ctx, "lk:$country", "https://itunes.apple.com/lookup?id=${ids.joinToString(",")}&entity=podcast") ?: return emptyList()
        val byId = parseSearch(lk).associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    private val DATE_FMTS = listOf("EEE, dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss zzz", "EEE, d MMM yyyy HH:mm:ss Z", "dd MMM yyyy HH:mm:ss Z")

    private fun parseDate(s: String): Long {
        for (f in DATE_FMTS) runCatching { return SimpleDateFormat(f, Locale.US).parse(s.trim())!!.time }
        return 0L
    }

    private fun parseDuration(s: String): Long {
        val t = s.trim()
        if (t.isEmpty()) return 0
        val p = t.split(':').mapNotNull { it.trim().toDoubleOrNull() }
        val sec = when (p.size) { 1 -> p[0]; 2 -> p[0] * 60 + p[1]; 3 -> p[0] * 3600 + p[1] * 60 + p[2]; else -> 0.0 }
        return (sec * 1000).toLong()
    }

    private fun stripHtml(s: String) = s.replace(Regex("<[^>]+>"), " ").replace("&nbsp;", " ").replace("&amp;", "&")
        .replace("&quot;", "\"").replace("&#39;", "'").replace(Regex("\\s+"), " ").trim()

    /** يقرأ موجز RSS ويعيد وصف البرنامج وحلقاته (الأحدث أولًا). */
    suspend fun episodes(ctx: Context, show: Show): Pair<String, List<Episode>> = withContext(Dispatchers.IO) {
        val f = File(File(ctx.cacheDir, "feeds").apply { mkdirs() }, show.feed.hashCode().toString() + ".xml")
        val body = Net.get(show.feed, 15000)?.takeIf { it.isNotBlank() }?.also { runCatching { f.writeText(it) } }
            ?: if (f.exists()) f.readText() else return@withContext "" to emptyList<Episode>()
        val out = ArrayList<Episode>()
        var channelDesc = ""
        runCatching {
            val p = Xml.newPullParser()
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            p.setInput(body.reader())
            var inItem = false
            var title = ""; var url = ""; var guid = ""; var date = ""; var dur = ""; var desc = ""; var img = ""
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT && out.size < 400) {
                if (ev == XmlPullParser.START_TAG) {
                    when (p.name) {
                        "item" -> { inItem = true; title = ""; url = ""; guid = ""; date = ""; dur = ""; desc = ""; img = "" }
                        "title" -> if (inItem) title = p.nextText()
                        "enclosure" -> if (inItem) url = p.getAttributeValue(null, "url") ?: ""
                        "guid" -> if (inItem) guid = p.nextText()
                        "pubDate" -> if (inItem) date = p.nextText()
                        "itunes:duration" -> if (inItem) dur = p.nextText()
                        "itunes:image" -> if (inItem) img = p.getAttributeValue(null, "href") ?: ""
                        "description", "itunes:summary" -> {
                            val t = p.nextText()
                            if (inItem) { if (desc.isBlank()) desc = t } else if (channelDesc.isBlank()) channelDesc = t
                        }
                    }
                } else if (ev == XmlPullParser.END_TAG && p.name == "item") {
                    inItem = false
                    if (url.isNotBlank()) {
                        val id = (guid.ifBlank { url }).hashCode().toUInt().toString(16)
                        out += Episode(
                            "ep:${show.id}:$id", stripHtml(title), show.title, show.id, img.ifBlank { show.art }, url,
                            parseDuration(dur), parseDate(date), stripHtml(desc).take(600),
                        )
                    }
                }
                ev = p.next()
            }
        }
        stripHtml(channelDesc).take(600) to out.sortedByDescending { it.date }
    }
}

/** حالة البودكاست على الجهاز: المتابعة، ومواضع الاستئناف، والمسموع، وروابط Spotify، ومؤقت النوم. */
object PodStore {
    private lateinit var sp: SharedPreferences
    private var started = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _follows = MutableStateFlow<List<Show>>(emptyList())
    val follows: StateFlow<List<Show>> = _follows.asStateFlow()
    private val _progress = MutableStateFlow<Map<String, Long>>(emptyMap())
    val progress: StateFlow<Map<String, Long>> = _progress.asStateFlow()
    private val _played = MutableStateFlow<Set<String>>(emptySet())
    val played: StateFlow<Set<String>> = _played.asStateFlow()
    private val _recent = MutableStateFlow<List<Episode>>(emptyList())
    val recent: StateFlow<List<Episode>> = _recent.asStateFlow()
    private val _links = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val links: StateFlow<List<Pair<String, String>>> = _links.asStateFlow()
    private val _sleepAt = MutableStateFlow(0L)
    /** 0 = متوقف، -1 = نهاية الحلقة، غير ذلك وقت الإيقاف. */
    val sleepAt: StateFlow<Long> = _sleepAt.asStateFlow()
    var speed: Float = 1f
        private set

    fun ensure(ctx: Context) {
        if (started) return
        started = true
        sp = ctx.applicationContext.getSharedPreferences("podcasts", Context.MODE_PRIVATE)
        _follows.value = readShows()
        _progress.value = runCatching { val o = JSONObject(sp.getString("progress", "{}")!!); o.keys().asSequence().associateWith { o.getLong(it) } }.getOrDefault(emptyMap())
        _played.value = sp.getStringSet("played", emptySet())!!.toSet()
        _recent.value = runCatching { val a = JSONArray(sp.getString("recent", "[]")); (0 until a.length()).map { epFrom(a.getJSONObject(it)) } }.getOrDefault(emptyList())
        _links.value = runCatching { val a = JSONArray(sp.getString("links", "[]")); (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getString("u") to o.optString("t") } } }.getOrDefault(emptyList())
        speed = sp.getFloat("speed", 1f)

        // استئناف الحلقة من آخر موضع
        Player.onLoaded = { t ->
            if (t.key.startsWith("ep:")) {
                Player.setSpeed(speed)
                val pos = _progress.value[t.key] ?: 0L
                if (pos > 5000 && t.key !in _played.value) Player.seekTo(pos)
            }
        }
        // حفظ الموضع كل 5 ثوانٍ، ومؤقت النوم
        scope.launch {
            while (true) {
                delay(5000)
                val st = Player.state.value
                val t = st.current
                if (t != null && t.key.startsWith("ep:") && st.playing) {
                    val pos = Player.positionMs()
                    val dur = st.durationMs
                    if (dur > 0 && pos > dur * .95) markPlayed(t.key, true) else saveProgress(t.key, pos)
                }
                val s = _sleepAt.value
                if (s > 0 && System.currentTimeMillis() >= s) { Player.pause(); _sleepAt.value = 0 }
                if (s == -1L && t != null && st.durationMs > 0 && st.durationMs - Player.positionMs() < 6000) { Player.pause(); _sleepAt.value = 0 }
            }
        }
    }

    private fun showJson(s: Show) = JSONObject().put("id", s.id).put("t", s.title).put("a", s.author).put("art", s.art).put("f", s.feed).put("g", s.genre)
    private fun readShows(): List<Show> = runCatching {
        val a = JSONArray(sp.getString("follows", "[]"))
        (0 until a.length()).map { val o = a.getJSONObject(it); Show(o.getString("id"), o.getString("t"), o.optString("a"), o.optString("art"), o.getString("f"), o.optString("g")) }
    }.getOrDefault(emptyList())

    private fun epJson(e: Episode) = JSONObject().put("k", e.key).put("t", e.title).put("s", e.show).put("sid", e.showId).put("art", e.art)
        .put("u", e.url).put("d", e.durationMs).put("date", e.date)
    private fun epFrom(o: JSONObject) = Episode(o.getString("k"), o.getString("t"), o.optString("s"), o.optString("sid"), o.optString("art"), o.getString("u"), o.optLong("d"), o.optLong("date"), "")

    fun isFollowed(id: String) = _follows.value.any { it.id == id }

    fun toggleFollow(s: Show): Boolean {
        val now = !isFollowed(s.id)
        _follows.update { if (now) listOf(s) + it else it.filter { x -> x.id != s.id } }
        sp.edit().putString("follows", JSONArray(_follows.value.map { showJson(it) }).toString()).apply()
        return now
    }

    fun notePlaying(e: Episode) {
        _recent.update { (listOf(e) + it.filter { x -> x.key != e.key }).take(30) }
        sp.edit().putString("recent", JSONArray(_recent.value.map { epJson(it) }).toString()).apply()
    }

    fun saveProgress(key: String, pos: Long) {
        _progress.update { it + (key to pos) }
        val o = JSONObject(); _progress.value.forEach { (k, v) -> o.put(k, v) }
        sp.edit().putString("progress", o.toString()).apply()
    }

    fun markPlayed(key: String, played: Boolean) {
        _played.update { if (played) it + key else it - key }
        sp.edit().putStringSet("played", _played.value).apply()
        if (!played) saveProgress(key, 0)
    }

    fun setSpeed(f: Float) {
        speed = f
        sp.edit().putFloat("speed", f).apply()
        if (Player.state.value.current?.key?.startsWith("ep:") == true) Player.setSpeed(f)
    }

    fun setSleep(minutes: Int) {
        _sleepAt.value = when {
            minutes == 0 -> 0L
            minutes < 0 -> -1L
            else -> System.currentTimeMillis() + minutes * 60_000L
        }
    }

    fun addLink(url: String, label: String): Boolean {
        if (Spotify.parse(url) == null) return false
        _links.update { (listOf(url to label) + it.filter { x -> x.first != url }).take(50) }
        sp.edit().putString("links", JSONArray(_links.value.map { JSONObject().put("u", it.first).put("t", it.second) }).toString()).apply()
        return true
    }

    fun removeLink(url: String) {
        _links.update { it.filter { x -> x.first != url } }
        sp.edit().putString("links", JSONArray(_links.value.map { JSONObject().put("u", it.first).put("t", it.second) }).toString()).apply()
    }
}
