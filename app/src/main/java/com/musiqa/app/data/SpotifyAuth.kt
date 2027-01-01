package com.musiqa.app.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * تسجيل الدخول بحساب Spotify (Authorization Code مع PKCE) — ميزة اختيارية تُفعَّل من الإعدادات.
 * عند إيقافها لا يتصل التطبيق بـ Spotify إطلاقًا، وتبقى روابط Spotify (Spotify.kt) كما هي.
 * لا يُحفظ أي سر داخل التطبيق: يحتاج المستخدم Client ID من لوحة Spotify for Developers.
 */
object SpotifyAuth {
    const val REDIRECT = "musiqa-login://callback"
    private const val SCOPES = "user-read-private playlist-read-private user-read-recently-played"
    private const val TOKEN_URL = "https://accounts.spotify.com/api/token"

    data class Profile(val name: String, val product: String)
    data class Entry(val title: String, val sub: String, val url: String)
    data class S(
        val enabled: Boolean = false,
        val clientId: String = "",
        val loggedIn: Boolean = false,
        val busy: Boolean = false,
        val profile: Profile? = null,
        val playlists: List<Entry> = emptyList(),
        val recent: List<Entry> = emptyList(),
        val error: String? = null,
    )

    private lateinit var sp: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(S())
    val state: StateFlow<S> = _state.asStateFlow()

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("spotify", Context.MODE_PRIVATE)
        _state.value = S(
            enabled = sp.getBoolean("on", false),
            clientId = sp.getString("cid", "") ?: "",
            loggedIn = sp.getString("rt", null) != null,
        )
    }

    fun setEnabled(on: Boolean) {
        sp.edit().putBoolean("on", on).apply()
        _state.update { it.copy(enabled = on, error = null) }
        if (on && _state.value.loggedIn && _state.value.profile == null) refresh()
    }

    fun setClientId(v: String) {
        val t = v.trim()
        sp.edit().putString("cid", t).apply()
        _state.update { it.copy(clientId = t, error = null) }
    }

    fun login(ctx: Context) {
        val cid = _state.value.clientId
        if (cid.isBlank()) { fail("اكتب Client ID أولًا."); return }
        val verifier = random(64)
        val st = random(16)
        sp.edit().putString("ver", verifier).putString("st", st).apply()
        val uri = Uri.parse("https://accounts.spotify.com/authorize").buildUpon()
            .appendQueryParameter("client_id", cid)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT)
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge(verifier))
            .appendQueryParameter("state", st)
            .build()
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { fail("لا يوجد متصفح لفتح صفحة تسجيل الدخول.") }
    }

    /** يستقبل musiqa-login://callback?code=…&state=… من MainActivity. */
    fun handleRedirect(uri: Uri) {
        if (!::sp.isInitialized) return
        val err = uri.getQueryParameter("error")
        if (err != null) { fail(if (err == "access_denied") "أُلغي تسجيل الدخول." else "تعذّر تسجيل الدخول ($err)."); return }
        val code = uri.getQueryParameter("code") ?: return
        if (uri.getQueryParameter("state") != sp.getString("st", null)) { fail("طلب تسجيل دخول غير صالح، حاول مرة أخرى."); return }
        val ver = sp.getString("ver", null) ?: return
        _state.update { it.copy(busy = true, error = null) }
        scope.launch {
            val body = post(
                TOKEN_URL,
                mapOf(
                    "grant_type" to "authorization_code", "code" to code, "redirect_uri" to REDIRECT,
                    "client_id" to _state.value.clientId, "code_verifier" to ver,
                ),
            )
            if (body == null || !saveTokens(body)) {
                _state.update { it.copy(busy = false, error = "تعذّر إكمال تسجيل الدخول. تأكد من Client ID ومن إضافة رابط الرجوع في لوحة Spotify.") }
                return@launch
            }
            sp.edit().remove("ver").remove("st").apply()
            _state.update { it.copy(loggedIn = true) }
            load()
        }
    }

    fun refresh() {
        if (!_state.value.loggedIn) return
        _state.update { it.copy(busy = true, error = null) }
        scope.launch { load() }
    }

    fun logout() {
        sp.edit().remove("at").remove("rt").remove("exp").apply()
        _state.update { S(enabled = it.enabled, clientId = it.clientId) }
    }

    // ---------- داخلي ----------
    private fun fail(msg: String) = _state.update { it.copy(busy = false, error = msg) }

    private fun load() {
        val tk = token()
        if (tk == null) {
            val still = sp.getString("rt", null) != null
            _state.update { it.copy(busy = false, loggedIn = still, error = "انتهت الجلسة. سجّل الدخول مرة أخرى.") }
            return
        }
        val (code, me) = get("/me", tk)
        if (code == 403) {
            fail("رفض Spotify الطلب. في وضع التطوير يجب أن يكون حسابك مضافًا في Users Management، وأن يكون صاحب التطبيق مشتركًا في Premium.")
            return
        }
        val profile = me?.let { b ->
            runCatching { JSONObject(b).let { o -> Profile(o.optString("display_name").ifBlank { o.optString("id") }, o.optString("product")) } }.getOrNull()
        }
        val pls = get("/me/playlists?limit=30", tk).second?.let { parsePlaylists(it) } ?: emptyList()
        val rec = get("/me/player/recently-played?limit=20", tk).second?.let { parseRecent(it) } ?: emptyList()
        _state.update {
            it.copy(busy = false, profile = profile, playlists = pls, recent = rec, error = if (profile == null) "تعذّر جلب بيانات الحساب." else null)
        }
    }

    private fun parsePlaylists(b: String): List<Entry> = runCatching {
        val a = JSONObject(b).optJSONArray("items") ?: return emptyList()
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val url = o.optJSONObject("external_urls")?.optString("spotify").orEmpty()
            if (url.isBlank()) return@mapNotNull null
            val n = o.optJSONObject("tracks")?.optInt("total") ?: o.optJSONObject("items")?.optInt("total") ?: 0
            val owner = o.optJSONObject("owner")?.optString("display_name").orEmpty()
            Entry(o.optString("name"), listOf(songsCount(n), owner).filter { it.isNotBlank() }.joinToString(" · "), url)
        }
    }.getOrDefault(emptyList())

    private fun parseRecent(b: String): List<Entry> = runCatching {
        val a = JSONObject(b).optJSONArray("items") ?: return emptyList()
        (0 until a.length()).mapNotNull { i ->
            val t = a.optJSONObject(i)?.optJSONObject("track") ?: return@mapNotNull null
            val url = t.optJSONObject("external_urls")?.optString("spotify").orEmpty()
            if (url.isBlank()) return@mapNotNull null
            val artist = t.optJSONArray("artists")?.optJSONObject(0)?.optString("name").orEmpty()
            Entry(t.optString("name"), artist, url)
        }.distinctBy { it.url }
    }.getOrDefault(emptyList())

    private fun saveTokens(json: String): Boolean = runCatching {
        val o = JSONObject(json)
        val at = o.optString("access_token")
        if (at.isBlank()) return false
        val e = sp.edit().putString("at", at)
            .putLong("exp", System.currentTimeMillis() + (o.optLong("expires_in", 3600) - 60) * 1000)
        val rt = o.optString("refresh_token")
        if (rt.isNotBlank()) e.putString("rt", rt)
        e.apply()
        true
    }.getOrDefault(false)

    private fun token(): String? {
        val at = sp.getString("at", null)
        if (at != null && System.currentTimeMillis() < sp.getLong("exp", 0L)) return at
        val rt = sp.getString("rt", null) ?: return null
        val body = post(TOKEN_URL, mapOf("grant_type" to "refresh_token", "refresh_token" to rt, "client_id" to _state.value.clientId))
            ?: return null
        return if (saveTokens(body)) sp.getString("at", null) else null
    }

    private fun get(path: String, tk: String): Pair<Int, String?> {
        val c = (URL("https://api.spotify.com/v1$path").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000; readTimeout = 10000
            setRequestProperty("Authorization", "Bearer $tk")
        }
        return try {
            val code = c.responseCode
            code to (if (code in 200..299) c.inputStream.bufferedReader().use { it.readText() } else null)
        } catch (_: Exception) {
            -1 to null
        } finally {
            c.disconnect()
        }
    }

    private fun post(url: String, form: Map<String, String>): String? {
        val data = form.entries.joinToString("&") { Uri.encode(it.key) + "=" + Uri.encode(it.value) }.toByteArray()
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000; readTimeout = 10000; requestMethod = "POST"; doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        }
        return try {
            c.outputStream.use { it.write(data) }
            if (c.responseCode in 200..299) c.inputStream.bufferedReader().use { it.readText() } else null
        } catch (_: Exception) {
            null
        } finally {
            c.disconnect()
        }
    }

    private fun random(n: Int): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        val r = SecureRandom()
        return String(CharArray(n) { chars[r.nextInt(chars.length)] })
    }

    private fun challenge(v: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest(v.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(d, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}
