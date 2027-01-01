package com.musiqa.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * مكتبة خطوط قابلة للتنزيل من Google Fonts (كلها برخص مفتوحة).
 * يُنزَّل لكل خط الأوزان 400 و500 و600 و700 (ما يتوفر منها) إلى ذاكرة التطبيق.
 */
object FontLib {
    data class Item(val id: String, val family: String, val name: String, val arabic: Boolean, val style: String)

    /** الخطوط العربية: أشهر الخطوط وأفخمها على Google Fonts. */
    val AR = listOf(
        Item("cairo", "Cairo", "القاهرة · Cairo", true, "عصري"),
        Item("tajawal", "Tajawal", "تجوال · Tajawal", true, "عصري"),
        Item("almarai", "Almarai", "المراعي · Almarai", true, "عصري"),
        Item("readex", "Readex Pro", "ريدكس · Readex Pro", true, "عصري"),
        Item("alexandria", "Alexandria", "الإسكندرية · Alexandria", true, "عصري"),
        Item("rubik", "Rubik", "روبيك · Rubik", true, "دائري"),
        Item("vazir", "Vazirmatn", "وزيرمتن · Vazirmatn", true, "عصري"),
        Item("notosans", "Noto Sans Arabic", "نوتو سانس · Noto Sans Arabic", true, "كلاسيكي"),
        Item("notokufi", "Noto Kufi Arabic", "نوتو كوفي · Noto Kufi Arabic", true, "كوفي"),
        Item("notonaskh", "Noto Naskh Arabic", "نوتو نسخ · Noto Naskh Arabic", true, "نسخ"),
        Item("amiri", "Amiri", "أميري · Amiri", true, "نسخ فاخر"),
        Item("scheherazade", "Scheherazade New", "شهرزاد · Scheherazade New", true, "نسخ فاخر"),
        Item("markazi", "Markazi Text", "مركزي · Markazi Text", true, "تحريري"),
        Item("elmessiri", "El Messiri", "المسيري · El Messiri", true, "فاخر"),
        Item("reemkufi", "Reem Kufi", "ريم كوفي · Reem Kufi", true, "كوفي فاخر"),
        Item("kufam", "Kufam", "كوفام · Kufam", true, "كوفي"),
        Item("changa", "Changa", "تشانجا · Changa", true, "هندسي"),
        Item("baloo", "Baloo Bhaijaan 2", "بالو · Baloo Bhaijaan 2", true, "دائري"),
        Item("harmattan", "Harmattan", "هرمتان · Harmattan", true, "بسيط"),
        Item("lateef", "Lateef", "لطيف · Lateef", true, "نسخ"),
        Item("mada", "Mada", "مدى · Mada", true, "بسيط"),
        Item("lemonada", "Lemonada", "ليمونادة · Lemonada", true, "مرح"),
        Item("lalezar", "Lalezar", "لاله‌زار · Lalezar", true, "عناوين"),
        Item("arefruqaa", "Aref Ruqaa", "عارف رقعة · Aref Ruqaa", true, "رقعة"),
        Item("marhey", "Marhey", "مرحى · Marhey", true, "مرح"),
        Item("mirza", "Mirza", "ميرزا · Mirza", true, "تقليدي"),
        Item("zain", "Zain", "زين · Zain", true, "عصري"),
        Item("ibmplexar", "IBM Plex Sans Arabic", "آي بي إم بلكس · IBM Plex Sans Arabic", true, "الافتراضي"),
    )

    /** الخطوط اللاتينية والأرقام. */
    val LA = listOf(
        Item("inter", "Inter", "Inter", false, "Default"),
        Item("manrope", "Manrope", "Manrope", false, "Modern"),
        Item("jakarta", "Plus Jakarta Sans", "Plus Jakarta Sans", false, "Modern"),
        Item("poppins", "Poppins", "Poppins", false, "Geometric"),
        Item("montserrat", "Montserrat", "Montserrat", false, "Geometric"),
        Item("dmsans", "DM Sans", "DM Sans", false, "Modern"),
        Item("outfit", "Outfit", "Outfit", false, "Geometric"),
        Item("figtree", "Figtree", "Figtree", false, "Friendly"),
        Item("sora", "Sora", "Sora", false, "Tech"),
        Item("urbanist", "Urbanist", "Urbanist", false, "Geometric"),
        Item("spacegrotesk", "Space Grotesk", "Space Grotesk", false, "Tech"),
        Item("worksans", "Work Sans", "Work Sans", false, "Neutral"),
        Item("ibmplex", "IBM Plex Sans", "IBM Plex Sans", false, "Neutral"),
        Item("roboto", "Roboto", "Roboto", false, "Neutral"),
        Item("opensans", "Open Sans", "Open Sans", false, "Neutral"),
        Item("lato", "Lato", "Lato", false, "Neutral"),
        Item("nunito", "Nunito", "Nunito", false, "Rounded"),
        Item("raleway", "Raleway", "Raleway", false, "Elegant"),
        Item("playfair", "Playfair Display", "Playfair Display", false, "Luxury serif"),
        Item("cormorant", "Cormorant Garamond", "Cormorant Garamond", false, "Luxury serif"),
        Item("lora", "Lora", "Lora", false, "Serif"),
        Item("merriweather", "Merriweather", "Merriweather", false, "Serif"),
        Item("librebask", "Libre Baskerville", "Libre Baskerville", false, "Serif"),
        Item("dmserif", "DM Serif Display", "DM Serif Display", false, "Display serif"),
        Item("oswald", "Oswald", "Oswald", false, "Condensed"),
        Item("bebas", "Bebas Neue", "Bebas Neue", false, "Display"),
        Item("jetbrains", "JetBrains Mono", "JetBrains Mono", false, "Mono"),
    )

    val WEIGHTS = listOf(400, 500, 600, 700)

    private lateinit var root: File
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _installed = MutableStateFlow<Set<String>>(emptySet())
    val installed: StateFlow<Set<String>> = _installed.asStateFlow()
    /** الخطوط الجاري تنزيلها. */
    private val _busy = MutableStateFlow<Set<String>>(emptySet())
    val busy: StateFlow<Set<String>> = _busy.asStateFlow()

    fun init(ctx: Context) {
        root = File(ctx.filesDir, "fonts").apply { mkdirs() }
        _installed.value = root.listFiles()?.filter { d -> d.isDirectory && (d.listFiles()?.any { it.length() > 10_000 } == true) }
            ?.map { it.name }?.toSet() ?: emptySet()
    }

    fun find(id: String): Item? = (AR + LA).firstOrNull { it.id == id }

    /** ملفات الخط المنزّلة: وزن → ملف. */
    fun files(id: String): Map<Int, File> {
        if (id.isBlank() || !::root.isInitialized) return emptyMap()
        val d = File(root, id)
        return WEIGHTS.mapNotNull { w -> File(d, "$w.ttf").takeIf { it.length() > 10_000 }?.let { w to it } }.toMap()
    }

    fun download(item: Item, onDone: (Boolean) -> Unit) {
        if (item.id in _busy.value) return
        _busy.update { it + item.id }
        scope.launch {
            val dir = File(root, item.id).apply { mkdirs() }
            var any = false
            for (w in WEIGHTS) {
                val ok = runCatching { fetchWeight(item.family, w, File(dir, "$w.ttf")) }.getOrDefault(false)
                any = any || ok
            }
            if (any) _installed.update { it + item.id } else dir.deleteRecursively()
            _busy.update { it - item.id }
            kotlinx.coroutines.withContext(Dispatchers.Main) { onDone(any) }
        }
    }

    fun remove(id: String) {
        if (!::root.isInitialized) return
        File(root, id).deleteRecursively()
        _installed.update { it - id }
    }

    /** يطلب CSS من Google Fonts لوزن واحد، ثم ينزّل ملف TTF المذكور فيه. */
    private fun fetchWeight(family: String, w: Int, out: File): Boolean {
        val css = http("https://fonts.googleapis.com/css2?family=" + family.replace(' ', '+') + ":wght@" + w)
            ?.toString(Charsets.UTF_8) ?: return false
        val url = Regex("url\\((https://fonts\\.gstatic\\.com/[^)]+)\\)").find(css)?.groupValues?.get(1) ?: return false
        val bytes = http(url) ?: return false
        if (bytes.size < 10_000) return false
        out.writeBytes(bytes)
        return true
    }

    private fun http(url: String): ByteArray? {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000; readTimeout = 20000
            // وكيل مستخدم بسيط: Google Fonts يعيد حينها روابط TTF بدل WOFF2
            setRequestProperty("User-Agent", "Musiqa/1.0")
        }
        return try {
            if (c.responseCode in 200..299) c.inputStream.use { it.readBytes() } else null
        } catch (_: Exception) {
            null
        } finally {
            c.disconnect()
        }
    }
}
