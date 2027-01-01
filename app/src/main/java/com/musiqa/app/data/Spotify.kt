package com.musiqa.app.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/**
 * ربط المحتوى بتطبيق Spotify حسب توثيق Spotify for Developers (Content Linking):
 * - إن كان التطبيق مثبتًا: يفتح رابط spotify.link/content_linking مع ‎$deeplink_path و‎$fallback_url.
 * - إن لم يكن مثبتًا: يفتح صفحة Spotify في المتجر مع referrer يحمل رابط الحملة.
 * التشغيل نفسه يتم داخل تطبيق Spotify؛ «موسيقى» لا يشغّل صوت Spotify.
 */
object Spotify {
    const val PKG = "com.spotify.music"

    data class Ref(val type: String, val id: String) {
        val uri get() = "spotify:$type:$id"
        val url get() = "https://open.spotify.com/$type/$id"
        val label get() = when (type) {
            "track" -> "أغنية"; "album" -> "ألبوم"; "playlist" -> "قائمة تشغيل"; "artist" -> "فنان"
            "show" -> "بودكاست"; "episode" -> "حلقة"; else -> "محتوى"
        }
    }

    private val TYPES = setOf("track", "album", "playlist", "artist", "show", "episode")

    /** يقبل https://open.spotify.com/album/ID أو spotify:album:ID. */
    fun parse(input: String): Ref? {
        val s = input.trim()
        if (s.startsWith("spotify:")) {
            val p = s.split(':')
            if (p.size >= 3 && p[1] in TYPES && p[2].isNotBlank()) return Ref(p[1], p[2])
            return null
        }
        val u = runCatching { Uri.parse(s) }.getOrNull() ?: return null
        if (u.host?.endsWith("open.spotify.com") != true) return null
        val seg = u.pathSegments.filter { !it.startsWith("intl-") }
        if (seg.size < 2 || seg[0] !in TYPES) return null
        return Ref(seg[0], seg[1])
    }

    fun installed(ctx: Context): Boolean = try {
        ctx.packageManager.getPackageInfo(PKG, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** يفتح رابط محتوى (open.spotify.com/...) أو رابط بحث في تطبيق Spotify. */
    fun open(ctx: Context, spotifyContent: String) {
        if (installed(ctx)) {
            val branchLink = "https://spotify.link/content_linking?~campaign=" + ctx.packageName +
                "&\$deeplink_path=" + Uri.encode(spotifyContent) + "&\$fallback_url=" + Uri.encode(spotifyContent)
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(branchLink)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { ctx.startActivity(i) } catch (_: ActivityNotFoundException) { openWeb(ctx, spotifyContent) }
        } else {
            installFromStore(ctx)
        }
    }

    fun installFromStore(ctx: Context) {
        val branchLink = Uri.encode("https://spotify.link/content_linking?~campaign=" + ctx.packageName)
        val referrer = "_branch_link=$branchLink"
        try {
            val uri = Uri.parse("market://details").buildUpon()
                .appendQueryParameter("id", PKG).appendQueryParameter("referrer", referrer).build()
            ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            val uri = Uri.parse("https://play.google.com/store/apps/details").buildUpon()
                .appendQueryParameter("id", PKG).appendQueryParameter("referrer", referrer).build()
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    private fun openWeb(ctx: Context, url: String) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun searchUrl(q: String) = "https://open.spotify.com/search/" + Uri.encode(q)
}
