package com.musiqa.app.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** أنماط الأسطح العائمة. */
enum class GlassStyle(val title: String) {
    Liquid("زجاج سائل"),
    Frosted("زجاج مصنفر"),
    Solid("معتم"),
}

val DEFAULT_TABS = listOf(Tab.Home, Tab.New, Tab.Radio, Tab.Podcast, Tab.Library)

/** إعدادات الشريط والإيماءات والزجاج — مستقلة عن بقية الإعدادات ولا تمسّها. */
@Immutable
data class Look(
    val tabs: List<Tab> = DEFAULT_TABS,
    val labels: Boolean = true,
    val swipeTabs: Boolean = true,
    val swipeTracks: Boolean = true,
    val glass: GlassStyle = GlassStyle.Liquid,
    val realBlur: Boolean = true,
    val blurLevel: Int = 1,
) {
    val blurDp: Dp get() = when (blurLevel) { 0 -> 14.dp; 2 -> 36.dp; else -> 24.dp }
}

val LocalLook = staticCompositionLocalOf { Look() }

object LookStore {
    private var prefs: SharedPreferences? = null
    private val _look = MutableStateFlow(Look())
    val look: StateFlow<Look> = _look.asStateFlow()

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("look", Context.MODE_PRIVATE)
        prefs = p
        _look.value = Look(
            tabs = clean(p.getString("tabs", null)?.split(',')?.mapNotNull { n -> Tab.entries.firstOrNull { it.name == n } }),
            labels = p.getBoolean("labels", true),
            swipeTabs = p.getBoolean("swipeTabs", true),
            swipeTracks = p.getBoolean("swipeTracks", true),
            glass = GlassStyle.entries.firstOrNull { it.name == p.getString("glass", null) } ?: GlassStyle.Liquid,
            realBlur = p.getBoolean("realBlur", true),
            blurLevel = p.getInt("blurLevel", 1).coerceIn(0, 2),
        )
    }

    fun clean(l: List<Tab>?): List<Tab> {
        val t = l.orEmpty().filter { it != Tab.Search }.distinct().take(5)
        return if (t.size < 3) DEFAULT_TABS else t
    }

    fun update(f: (Look) -> Look) {
        val n = f(_look.value).let { it.copy(tabs = clean(it.tabs), blurLevel = it.blurLevel.coerceIn(0, 2)) }
        _look.value = n
        prefs?.edit()
            ?.putString("tabs", n.tabs.joinToString(",") { it.name })
            ?.putBoolean("labels", n.labels)
            ?.putBoolean("swipeTabs", n.swipeTabs)
            ?.putBoolean("swipeTracks", n.swipeTracks)
            ?.putString("glass", n.glass.name)
            ?.putBoolean("realBlur", n.realBlur)
            ?.putInt("blurLevel", n.blurLevel)
            ?.apply()
    }

    fun reset() = update { Look() }
}
