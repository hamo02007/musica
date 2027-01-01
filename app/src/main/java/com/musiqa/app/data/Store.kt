package com.musiqa.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

enum class ThemeMode { System, Dark, Light }
enum class PerfMode { High, Balanced, Lite }

data class Settings(
    val theme: ThemeMode = ThemeMode.Dark,
    val perf: PerfMode = PerfMode.Balanced,
    val perfChosen: Boolean = false,
    val reduceMotion: Boolean = false,
    val reduceTransparency: Boolean = false,
    val highContrast: Boolean = false,
    val onlineLyrics: Boolean = true,
    val radioCountry: String = "EG",
    val haptics: Boolean = true,
    /** ألوان التطبيق من أكثر 3 ألوان في غلاف ما يُشغَّل الآن. */
    val artTheme: Boolean = false,
    /** لون التمييز المختار (ARGB)، و0 يعني اللون الافتراضي. */
    val accent: Long = 0L,
    /** معرّف الخط العربي واللاتيني من مكتبة الخطوط، والفارغ يعني الخط الافتراضي. */
    val fontAr: String = "",
    val fontLa: String = "",
)

/** حالة المستخدم المحلية: المفضلة والسجل والقوائم والإعدادات. كلها على الجهاز فقط. */
object Store {
    private lateinit var sp: SharedPreferences

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    /** مفاتيح المفضلة: s:<id> أغنية، al:<id> ألبوم، st:<uuid> محطة. */
    private val _favs = MutableStateFlow<Set<String>>(emptySet())
    val favs: StateFlow<Set<String>> = _favs.asStateFlow()

    private val _plays = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val plays: StateFlow<Map<Long, Int>> = _plays.asStateFlow()

    /** آخر ما استُمع إليه (مفاتيح: al:<id> / ar:<name> / st:<uuid> / pl:<id>)، الأحدث أولًا. */
    private val _recent = MutableStateFlow<List<String>>(emptyList())
    val recent: StateFlow<List<String>> = _recent.asStateFlow()

    /** سجل الأغاني المشغلة (معرّفات)، الأحدث أولًا. */
    private val _history = MutableStateFlow<List<Long>>(emptyList())
    val history: StateFlow<List<Long>> = _history.asStateFlow()

    private val _playlists = MutableStateFlow<List<UserPlaylist>>(emptyList())
    val playlists: StateFlow<List<UserPlaylist>> = _playlists.asStateFlow()

    private val _searches = MutableStateFlow<List<String>>(emptyList())
    val searches: StateFlow<List<String>> = _searches.asStateFlow()

    private val _hidden = MutableStateFlow<Set<Long>>(emptySet())
    val hidden: StateFlow<Set<Long>> = _hidden.asStateFlow()

    private val _libRows = MutableStateFlow(listOf("pl", "ar", "al", "so", "fa"))
    val libRows: StateFlow<List<String>> = _libRows.asStateFlow()

    /** ترتيب «أفضل الأغاني» في آخر أسبوع، لحساب مؤشرات الصعود والهبوط. */
    private val _rankSnap = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val rankSnap: StateFlow<Map<Long, Int>> = _rankSnap.asStateFlow()
    private var rankSnapTime = 0L

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("musiqa", Context.MODE_PRIVATE)
        _settings.value = readSettings()
        _favs.value = sp.getStringSet("favs", emptySet())!!.toSet()
        _plays.value = readLongIntMap("plays")
        _recent.value = readList("recent")
        _history.value = readList("history").mapNotNull { it.toLongOrNull() }
        _searches.value = readList("searches")
        _hidden.value = readList("hidden").mapNotNull { it.toLongOrNull() }.toSet()
        _libRows.value = readList("libRows").ifEmpty { listOf("pl", "ar", "al", "so", "fa") }
        _rankSnap.value = readLongIntMap("rankSnap")
        rankSnapTime = sp.getLong("rankSnapTime", 0L)
        _playlists.value = runCatching {
            val a = JSONArray(sp.getString("playlists", "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val ids = o.getJSONArray("ids")
                UserPlaylist(o.getString("id"), o.getString("name"), (0 until ids.length()).map { ids.getLong(it) }, o.optLong("created"))
            }
        }.getOrDefault(emptyList())
    }

    // ---------- الإعدادات ----------
    private fun readSettings() = Settings(
        theme = runCatching { ThemeMode.valueOf(sp.getString("theme", "Dark")!!) }.getOrDefault(ThemeMode.Dark),
        perf = runCatching { PerfMode.valueOf(sp.getString("perf", "Balanced")!!) }.getOrDefault(PerfMode.Balanced),
        perfChosen = sp.getBoolean("perfChosen", false),
        reduceMotion = sp.getBoolean("rm", false),
        reduceTransparency = sp.getBoolean("rt", false),
        highContrast = sp.getBoolean("hc", false),
        onlineLyrics = sp.getBoolean("onlineLyrics", true),
        radioCountry = sp.getString("radioCountry", "EG")!!,
        haptics = sp.getBoolean("haptics", true),
        artTheme = sp.getBoolean("artTheme", false),
        accent = sp.getLong("accent", 0L),
        fontAr = sp.getString("fontAr", "") ?: "",
        fontLa = sp.getString("fontLa", "") ?: "",
    )

    fun updateSettings(f: (Settings) -> Settings) {
        _settings.update(f)
        val s = _settings.value
        sp.edit()
            .putString("theme", s.theme.name).putString("perf", s.perf.name).putBoolean("perfChosen", s.perfChosen)
            .putBoolean("rm", s.reduceMotion).putBoolean("rt", s.reduceTransparency).putBoolean("hc", s.highContrast)
            .putBoolean("onlineLyrics", s.onlineLyrics).putString("radioCountry", s.radioCountry)
            .putBoolean("haptics", s.haptics)
            .putBoolean("artTheme", s.artTheme).putLong("accent", s.accent)
            .putString("fontAr", s.fontAr).putString("fontLa", s.fontLa)
            .apply()
    }

    // ---------- المفضلة ----------
    fun isFav(key: String) = key in _favs.value
    fun toggleFav(key: String): Boolean {
        val now = key !in _favs.value
        _favs.update { if (now) it + key else it - key }
        sp.edit().putStringSet("favs", _favs.value).apply()
        return now
    }

    // ---------- التشغيل والسجل ----------
    fun notePlayed(t: Track) {
        val s = t.song
        if (s != null) {
            _plays.update { it + (s.id to ((it[s.id] ?: 0) + 1)) }
            writeLongIntMap("plays", _plays.value)
            _history.update { (listOf(s.id) + it.filter { x -> x != s.id }).take(200) }
            writeList("history", _history.value.map { it.toString() })
        }
    }

    fun noteRecent(key: String) {
        _recent.update { (listOf(key) + it.filter { x -> x != key }).take(30) }
        writeList("recent", _recent.value)
    }

    fun clearHistory() {
        _history.value = emptyList()
        writeList("history", emptyList())
    }

    // ---------- البحث ----------
    fun addSearch(q: String) {
        val t = q.trim()
        if (t.length < 2) return
        _searches.update { (listOf(t) + it.filter { x -> normalizeAr(x) != normalizeAr(t) }).take(12) }
        writeList("searches", _searches.value)
    }

    fun removeSearch(q: String) {
        _searches.update { it - q }
        writeList("searches", _searches.value)
    }

    fun clearSearches() {
        _searches.value = emptyList()
        writeList("searches", emptyList())
    }

    // ---------- قوائم التشغيل ----------
    fun createPlaylist(name: String, first: List<Long> = emptyList()): UserPlaylist {
        val p = UserPlaylist("p" + System.currentTimeMillis(), name.trim().ifBlank { "قائمة جديدة" }, first.distinct(), System.currentTimeMillis())
        _playlists.update { listOf(p) + it }
        savePlaylists()
        return p
    }

    fun addToPlaylist(id: String, songIds: List<Long>) {
        _playlists.update { l -> l.map { if (it.id == id) it.copy(songIds = (it.songIds + songIds).distinct()) else it } }
        savePlaylists()
    }

    fun removeFromPlaylist(id: String, songId: Long) {
        _playlists.update { l -> l.map { if (it.id == id) it.copy(songIds = it.songIds - songId) else it } }
        savePlaylists()
    }

    fun deletePlaylist(id: String) {
        _playlists.update { l -> l.filter { it.id != id } }
        savePlaylists()
    }

    private fun savePlaylists() {
        val a = JSONArray()
        _playlists.value.forEach { p ->
            a.put(JSONObject().put("id", p.id).put("name", p.name).put("created", p.created).put("ids", JSONArray(p.songIds)))
        }
        sp.edit().putString("playlists", a.toString()).apply()
    }

    // ---------- المكتبة ----------
    fun hideAlbum(id: Long) {
        _hidden.update { it + id }
        writeList("hidden", _hidden.value.map { it.toString() })
    }

    fun unhideAll() {
        _hidden.value = emptySet()
        writeList("hidden", emptyList())
    }

    fun setLibRows(rows: List<String>) {
        _libRows.value = rows
        writeList("libRows", rows)
    }

    /** يحفظ لقطة الترتيب مرة أسبوعيًا، ليقارن بها ترتيب «أفضل الأغاني» الحالي. */
    fun maybeSnapshotRanks(current: List<Long>) {
        val now = System.currentTimeMillis()
        if (rankSnapTime == 0L || now - rankSnapTime > 7L * 24 * 3600 * 1000) {
            val m = current.withIndex().associate { it.value to it.index + 1 }
            _rankSnap.value = m
            writeLongIntMap("rankSnap", m)
            rankSnapTime = now
            sp.edit().putLong("rankSnapTime", now).apply()
        }
    }

    // ---------- أدوات ----------
    private fun readList(k: String): List<String> = runCatching {
        val a = JSONArray(sp.getString(k, "[]"))
        (0 until a.length()).map { a.getString(it) }
    }.getOrDefault(emptyList())

    private fun writeList(k: String, l: List<String>) {
        sp.edit().putString(k, JSONArray(l).toString()).apply()
    }

    private fun readLongIntMap(k: String): Map<Long, Int> = runCatching {
        val o = JSONObject(sp.getString(k, "{}")!!)
        o.keys().asSequence().associate { it.toLong() to o.getInt(it) }
    }.getOrDefault(emptyMap())

    private fun writeLongIntMap(k: String, m: Map<Long, Int>) {
        val o = JSONObject()
        m.forEach { (a, b) -> o.put(a.toString(), b) }
        sp.edit().putString(k, o.toString()).apply()
    }
}
