package com.musiqa.app.ui.screens

import androidx.compose.ui.graphics.Color
import com.musiqa.app.data.Album
import com.musiqa.app.data.ArtRef
import com.musiqa.app.data.Library
import com.musiqa.app.data.Song
import com.musiqa.app.data.Store
import com.musiqa.app.data.normalizeAr
import java.util.Calendar
import kotlin.random.Random

/** قائمة محسوبة من مكتبة الجهاز وسجل الاستماع. */
data class SmartList(val id: String, val title: String, val curator: String, val desc: String, val songs: List<Song>, val art: ArtRef)

/** فئات البحث الـ14 (تدرجات 135°)، وكل فئة مرتبطة بكلمات للنوع في الجهاز ووسم في دليل الراديو. */
data class Category(val name: String, val c1: Color, val c2: Color, val genreKeys: List<String>, val radioTag: String?)

val CATEGORIES = listOf(
    Category("بوب عربي", Color(0xFFFF2D55), Color(0xFF8E24AA), listOf("arab", "عرب"), "arabic pop"),
    Category("أغاني مصرية", Color(0xFFFF9500), Color(0xFFE02E38), listOf("egypt", "مصر", "shaabi", "شعبي", "mahraganat"), "egypt"),
    Category("خليجي", Color(0xFF00C7BE), Color(0xFF0052A3), listOf("khaleeji", "gulf", "خليج"), "khaleeji"),
    Category("طرب", Color(0xFF1E3C72), Color(0xFF2A5298), listOf("tarab", "طرب", "classic arab"), "tarab"),
    Category("هيب هوب", Color(0xFFC31432), Color(0xFF240B36), listOf("hip", "rap", "راب"), "hip-hop"),
    Category("بوب", Color(0xFFFF5E7E), Color(0xFFFF9966), listOf("pop"), "pop"),
    Category("هادئة", Color(0xFF4E54C8), Color(0xFF8F94FB), listOf("chill", "ambient", "relax", "lofi", "هاد"), "chillout"),
    Category("رياضة", Color(0xFF11998E), Color(0xFF38EF7D), listOf("workout", "dance", "edm"), "dance"),
    Category("روك", Color(0xFF333333), Color(0xFFDD1818), listOf("rock", "metal", "روك"), "rock"),
    Category("إلكترونية", Color(0xFF00B34A), Color(0xFF0575E6), listOf("electr", "techno", "house", "trance"), "electronic"),
    Category("كلاسيكية", Color(0xFFB79891), Color(0xFF4B3B2F), listOf("classic", "orchestr", "كلاسيك"), "classical"),
    Category("جاز", Color(0xFF141E30), Color(0xFF753A88), listOf("jazz", "blues", "جاز"), "jazz"),
    Category("حالات مزاجية", Color(0xFFDA4453), Color(0xFF89216B), listOf("soul", "r&b", "rnb", "acoustic"), "soul"),
    Category("القوائم الأعلى", Color(0xFFFA243C), Color(0xFFB3002D), emptyList(), null),
)

fun songsForCategory(lib: Library, cat: Category): List<Song> {
    if (cat.genreKeys.isEmpty()) return topSongs(lib, 50)
    return lib.songs.filter { s ->
        val g = normalizeAr(s.genre ?: return@filter false)
        cat.genreKeys.any { g.contains(normalizeAr(it)) }
    }
}

fun topSongs(lib: Library, n: Int): List<Song> {
    val plays = Store.plays.value
    return lib.songs.filter { (plays[it.id] ?: 0) > 0 }.sortedByDescending { plays[it.id] ?: 0 }.take(n)
}

fun recentlyAddedSongs(lib: Library, n: Int = 60) = lib.songs.sortedByDescending { it.dateAdded }.take(n)
fun recentlyAddedAlbums(lib: Library, hidden: Set<Long>, n: Int = 40) =
    lib.albums.filter { it.id !in hidden }.sortedByDescending { it.dateAdded }.take(n)
fun newReleases(lib: Library, hidden: Set<Long>, n: Int = 30): List<Album> =
    lib.albums.filter { it.id !in hidden }.sortedWith(compareByDescending<Album> { it.year }.thenByDescending { it.dateAdded }).take(n)

private fun daySeed(): Long {
    val c = Calendar.getInstance()
    return c.get(Calendar.YEAR) * 1000L + c.get(Calendar.DAY_OF_YEAR)
}

/** مزيج اليوم: يتجدد كل يوم، ويميل لما تسمعه أكثر مع أغانٍ لم تسمعها. */
fun dailyMix(lib: Library): List<Song> {
    if (lib.songs.isEmpty()) return emptyList()
    val rnd = Random(daySeed())
    val plays = Store.plays.value
    val fav = lib.songs.filter { (plays[it.id] ?: 0) > 0 }.shuffled(rnd).take(15)
    val fresh = lib.songs.filter { (plays[it.id] ?: 0) == 0 }.shuffled(rnd).take(25 - fav.size)
    return (fav + fresh).shuffled(rnd)
}

fun forgotten(lib: Library): List<Song> {
    val hist = Store.history.value.take(60).toSet()
    val plays = Store.plays.value
    return lib.songs.filter { (plays[it.id] ?: 0) >= 2 && it.id !in hist }.shuffled(Random(daySeed())).take(30)
}

fun favSongs(lib: Library): List<Song> {
    val f = Store.favs.value
    return lib.songs.filter { "s:${it.id}" in f }
}

fun genreMixes(lib: Library): List<SmartList> = lib.genres.take(8).map { g ->
    val songs = lib.songs.filter { it.genre == g }.shuffled(Random(daySeed() + g.hashCode()))
    SmartList("mix:$g", "مزيج $g", "موسيقى", "أغانٍ من نوع $g في مكتبتك، بترتيب يتجدد يوميًا.", songs, songs.firstOrNull()?.let { ArtRef.AlbumArt(it.albumId, it.uri) } ?: ArtRef.Gen(g.hashCode()))
}

fun artistMixes(lib: Library): List<SmartList> {
    val plays = Store.plays.value
    return lib.artists.filter { it.songs.size >= 3 }
        .sortedByDescending { a -> a.songs.sumOf { plays[it.id] ?: 0 } }
        .take(8).map { a ->
            SmartList("mixa:${a.name}", "مزيج ${a.name}", "موسيقى", "أغاني ${a.name} وما يشبهها من مكتبتك.", (a.songs + lib.songs.filter { s -> s.genre != null && s.genre == a.songs.firstOrNull()?.genre && s.artist != a.name }.take(15)).shuffled(Random(daySeed())), a.albums.firstOrNull()?.let { ArtRef.AlbumArt(it.id, it.songs.firstOrNull()?.uri) } ?: ArtRef.Gen(a.name.hashCode()))
        }
}

/** يحل معرّف قائمة (ذكية أو من المستخدم) إلى محتواها. */
fun resolveList(id: String, lib: Library): SmartList? {
    fun art(s: List<Song>, seed: Int) = s.firstOrNull()?.let { ArtRef.AlbumArt(it.albumId, it.uri) } ?: ArtRef.Gen(seed)
    return when {
        id == "daily" -> dailyMix(lib).let { SmartList(id, "مزيج اليوم", "موسيقى", "مزيج يتجدد كل صباح من أكثر ما تسمعه وما لم تكتشفه بعد في مكتبتك.", it, art(it, 10)) }
        id == "fav" -> favSongs(lib).let { SmartList(id, "المفضلة", "أنت", "كل أغنية ميّزتها بنجمة.", it, art(it, 1)) }
        id == "top" -> topSongs(lib, 50).let { SmartList(id, "الأكثر استماعًا", "موسيقى", "أغانيك الأكثر تشغيلًا على هذا الجهاز.", it, art(it, 6)) }
        id == "recent" -> recentlyAddedSongs(lib, 100).let { SmartList(id, "أُضيف مؤخرًا", "موسيقى", "أحدث الأغاني التي وصلت إلى جهازك.", it, art(it, 2)) }
        id == "forgotten" -> forgotten(lib).let { SmartList(id, "عودة إلى المفضّلات", "موسيقى", "أغانٍ أحببتها ولم تسمعها منذ فترة.", it, art(it, 11)) }
        id.startsWith("mix:") -> genreMixes(lib).firstOrNull { it.id == id }
        id.startsWith("mixa:") -> artistMixes(lib).firstOrNull { it.id == id }
        id.startsWith("p") -> Store.playlists.value.firstOrNull { it.id == id }?.let { p ->
            val songs = p.songIds.mapNotNull { lib.song(it) }
            SmartList(p.id, p.name, "قائمتك", "قائمة تشغيل أنشأتها.", songs, art(songs, p.name.hashCode()))
        }
        else -> null
    }
}
