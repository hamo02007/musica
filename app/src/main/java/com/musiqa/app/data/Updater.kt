package com.musiqa.app.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.musiqa.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * التحقق من التحديثات عبر آخر إصدار منشور على GitHub Releases للمستودع.
 * رقم الإصدار في الوسم (v1.0.N) يقابل versionCode = N في build.gradle.kts.
 */
object Updater {
    const val REPO = "hamo02007/musica"
    private const val DAY = 24L * 3600 * 1000

    data class Release(val code: Int, val version: String, val notes: String, val apkUrl: String, val sizeBytes: Long)

    sealed interface St {
        data object Idle : St
        data object Checking : St
        data object UpToDate : St
        data class Available(val r: Release) : St
        data class Downloading(val r: Release, val pct: Int) : St
        data class Ready(val r: Release, val file: File) : St
        data class Failed(val msg: String) : St
    }

    private lateinit var sp: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val _state = MutableStateFlow<St>(St.Idle)
    val state: StateFlow<St> = _state.asStateFlow()

    private val _auto = MutableStateFlow(true)
    val auto: StateFlow<Boolean> = _auto.asStateFlow()

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("updater", Context.MODE_PRIVATE)
        _auto.value = sp.getBoolean("auto", true)
    }

    fun setAuto(on: Boolean) {
        _auto.value = on
        sp.edit().putBoolean("auto", on).apply()
    }

    /** يُستدعى عند فتح التطبيق: يتحقق بصمت مرة يوميًا إذا كان الخيار مفعّلًا. */
    fun autoCheckIfDue(ctx: Context) {
        if (!_auto.value) return
        if (System.currentTimeMillis() - sp.getLong("last", 0L) < DAY) return
        check(ctx, silent = true)
    }

    fun check(ctx: Context, silent: Boolean = false) {
        if (job?.isActive == true) return
        val app = ctx.applicationContext
        job = scope.launch {
            if (!silent) _state.value = St.Checking
            if (!Net.online(app)) {
                if (!silent) _state.value = St.Failed("لا يوجد اتصال بالإنترنت.")
                return@launch
            }
            val body = Net.get("https://api.github.com/repos/$REPO/releases/latest", 10000)
            sp.edit().putLong("last", System.currentTimeMillis()).apply()
            val r = if (body.isNullOrBlank()) null else parse(body)
            val next: St? = when {
                body == null -> St.Failed("تعذّر الوصول إلى خادم التحديثات.")
                r == null -> St.Failed("لا توجد إصدارات منشورة بعد.")
                r != null && r.code > BuildConfig.VERSION_CODE -> St.Available(r)
                else -> St.UpToDate
            }
            if (next is St.Available || !silent) _state.value = next ?: St.Idle
        }
    }

    private fun parse(json: String): Release? = runCatching {
        val o = JSONObject(json)
        val tag = o.optString("tag_name")
        val code = Regex("(\\d+)$").find(tag)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val assets = o.optJSONArray("assets") ?: return null
        var url = ""
        var size = 0L
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                url = a.optString("browser_download_url")
                size = a.optLong("size")
                break
            }
        }
        if (url.isBlank()) return null
        Release(code, tag.removePrefix("v"), o.optString("body"), url, size)
    }.getOrNull()

    fun download(ctx: Context, r: Release) {
        if (job?.isActive == true) return
        val app = ctx.applicationContext
        job = scope.launch {
            _state.value = St.Downloading(r, 0)
            val dir = File(app.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            val f = File(dir, "Musiqa-${r.version}.apk")
            val ok = runCatching {
                val c = (URL(r.apkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000; readTimeout = 30000; instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Musiqa-Updater")
                }
                try {
                    if (c.responseCode !in 200..299) error("http ${c.responseCode}")
                    val total = c.contentLengthLong.takeIf { it > 0 } ?: r.sizeBytes
                    c.inputStream.use { inp ->
                        f.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            var done = 0L
                            var last = -1
                            while (true) {
                                val n = inp.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                done += n
                                if (total > 0) {
                                    val p = (done * 100 / total).toInt().coerceIn(0, 100)
                                    if (p != last) { last = p; _state.value = St.Downloading(r, p) }
                                }
                            }
                        }
                    }
                } finally {
                    c.disconnect()
                }
                true
            }.getOrDefault(false)
            if (ok && f.length() > 0) {
                _state.value = St.Ready(r, f)
                withContext(Dispatchers.Main) { install(app, f) }
            } else {
                f.delete()
                _state.value = St.Failed("تعذّر تنزيل التحديث. حاول مرة أخرى.")
            }
        }
    }

    /** يفتح شاشة التثبيت في النظام. إن لم يُسمح بعد بتثبيت التطبيقات، يفتح شاشة السماح أولًا. */
    fun install(ctx: Context, f: File) {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            runCatching {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }
    }
}
