package com.musiqa.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** عنصر داخل أيقونة: مسار مرسوم بخط أو معبأ. */
internal class El(val d: String, val fill: Boolean = false, val stroke: Boolean = true, val sw: Float? = null)

private fun c(cx: Float, cy: Float, r: Float) = "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0z"
private fun r(x: Float, y: Float, w: Float, h: Float, rx: Float): String {
    val k = rx.coerceAtMost(minOf(w, h) / 2)
    return "M${x + k},${y}h${w - 2 * k}a$k,$k 0 0 1 $k,${k}v${h - 2 * k}a$k,$k 0 0 1 ${-k},${k}h${-(w - 2 * k)}a$k,$k 0 0 1 ${-k},${-k}v${-(h - 2 * k)}a$k,$k 0 0 1 $k,${-k}z"
}

private const val HOME = "M4 10.2 12 4l8 6.2V19a1.5 1.5 0 0 1-1.5 1.5H15v-5.5H9v5.5H5.5A1.5 1.5 0 0 1 4 19z"
private val GRID = listOf(r(4f, 4f, 7f, 7f, 2f), r(13f, 4f, 7f, 7f, 2f), r(4f, 13f, 7f, 7f, 2f), r(13f, 13f, 7f, 7f, 2f))
private const val WAVES = "M8.2 8.2a5.4 5.4 0 0 0 0 7.6M15.8 8.2a5.4 5.4 0 0 1 0 7.6M5.4 5.4a9.3 9.3 0 0 0 0 13.2M18.6 5.4a9.3 9.3 0 0 1 0 13.2"
private val LIB = listOf(r(3.5f, 5f, 4f, 15f, 1.2f), r(9.5f, 5f, 4f, 15f, 1.2f), "M15.5 6.3l3.4-.9 2.9 13.6-3.4.9z")

/** رمز البودكاست: حلقتا بث مفتوحتان من الأسفل + رأس دائري + ساق كبسولية. */
private const val POD_RINGS = "M6.21 17.89A9 9 0 1 1 17.79 17.89M8.46 14.54A5 5 0 1 1 15.54 14.54"
private val POD_HEAD = c(12f, 10.6f, 2.1f)
private val POD_STEM = r(10.7f, 14.2f, 2.6f, 7.3f, 1.3f)

/** عائلة أيقونات أصلية واحدة على شبكة 24، بنهايات دائرية (DESIGN_SYSTEM §9). */
enum class Icon(internal val els: List<El>) {
    Home(listOf(El(HOME))), HomeF(listOf(El(HOME, fill = true))),
    Grid(GRID.map { El(it) }), GridF(GRID.map { El(it, fill = true) }),
    Radio(listOf(El(c(12f, 12f, 2f)), El(WAVES))),
    RadioF(listOf(El(c(12f, 12f, 2.6f), fill = true, stroke = false), El(WAVES, sw = 2.2f))),
    Lib(LIB.map { El(it) }), LibF(LIB.map { El(it, fill = true) }),
    Podcast(listOf(El(POD_RINGS), El(POD_HEAD, fill = true, stroke = false), El(POD_STEM, fill = true, stroke = false))),
    PodcastF(listOf(El(POD_RINGS, sw = 2.3f), El(c(12f, 10.6f, 2.5f), fill = true, stroke = false), El(r(10.5f, 14f, 3f, 7.6f, 1.5f), fill = true, stroke = false))),
    Search(listOf(El(c(10.8f, 10.8f, 6.3f)), El("M15.6 15.6 20 20"))),
    Play(listOf(El("M8 5.3c0-1 1.1-1.6 1.9-1.1l10 6.7c.8.5.8 1.7 0 2.2l-10 6.7C9.1 20.3 8 19.7 8 18.7z", fill = true, stroke = false))),
    Pause(listOf(El(r(6f, 4.5f, 4.4f, 15f, 1.6f), fill = true, stroke = false), El(r(13.6f, 4.5f, 4.4f, 15f, 1.6f), fill = true, stroke = false))),
    Next(listOf(El("M2.5 6.7c0-.9 1-1.4 1.7-.9l7.2 5.3c.6.5.6 1.3 0 1.8l-7.2 5.3c-.7.5-1.7 0-1.7-.9zM12.3 6.7c0-.9 1-1.4 1.7-.9l7.2 5.3c.6.5.6 1.3 0 1.8L14 18.2c-.7.5-1.7 0-1.7-.9z", fill = true, stroke = false))),
    Prev(listOf(El("M21.5 6.7c0-.9-1-1.4-1.7-.9l-7.2 5.3c-.6.5-.6 1.3 0 1.8l7.2 5.3c.7.5 1.7 0 1.7-.9zM11.7 6.7c0-.9-1-1.4-1.7-.9L2.8 11.1c-.6.5-.6 1.3 0 1.8l7.2 5.3c.7.5 1.7 0 1.7-.9z", fill = true, stroke = false))),
    Star(listOf(El("M12 3.8l2.4 5 5.5.8-4 3.8 1 5.4L12 16.3l-4.9 2.5 1-5.4-4-3.8 5.5-.8z"))),
    StarF(listOf(El("M12 3.8l2.4 5 5.5.8-4 3.8 1 5.4L12 16.3l-4.9 2.5 1-5.4-4-3.8 5.5-.8z", fill = true))),
    More(listOf(El(c(5.5f, 12f, 1.8f), fill = true, stroke = false), El(c(12f, 12f, 1.8f), fill = true, stroke = false), El(c(18.5f, 12f, 1.8f), fill = true, stroke = false))),
    Lyrics(listOf(El("M4 6.2A2.2 2.2 0 0 1 6.2 4h11.6A2.2 2.2 0 0 1 20 6.2v8.6a2.2 2.2 0 0 1-2.2 2.2H11l-4.5 3.4V17h-.3A2.2 2.2 0 0 1 4 14.8z"), El("M9.6 8.4c-.9.3-1.4 1-1.4 2.1M13.6 8.4c-.9.3-1.4 1-1.4 2.1"))),
    Queue(listOf(El("M9 6.5h11M9 12h11M9 17.5h11"), El(c(4.6f, 6.5f, 1.1f), fill = true, stroke = false), El(c(4.6f, 12f, 1.1f), fill = true, stroke = false), El(c(4.6f, 17.5f, 1.1f), fill = true, stroke = false))),
    Output(listOf(El("M6.4 16.4a8 8 0 1 1 11.2 0M9 13.9a4.5 4.5 0 1 1 6 0"), El("M7.5 20h9L12 14.6z", fill = true, stroke = false))),
    Shuffle(listOf(El("M3 7h3.5c2 0 3.3 1 4.4 2.8l2.2 4.4C14.2 16 15.5 17 17.5 17H21M3 17h3.5c1.2 0 2.1-.4 2.9-1.1M15 7.6c.7-.4 1.5-.6 2.5-.6H21M18.5 4.5 21 7l-2.5 2.5M18.5 14.5 21 17l-2.5 2.5"))),
    Repeat(listOf(El("M4 11.5V10a3.5 3.5 0 0 1 3.5-3.5H20M17 3.5l3 3-3 3M20 12.5V14a3.5 3.5 0 0 1-3.5 3.5H4M7 20.5l-3-3 3-3"))),
    Inf(listOf(El("M12 12c-1.9-2.5-3.5-3.9-5.5-3.9a3.9 3.9 0 0 0 0 7.8c2 0 3.6-1.4 5.5-3.9s3.5-3.9 5.5-3.9a3.9 3.9 0 0 1 0 7.8c-2 0-3.6-1.4-5.5-3.9z"))),
    /** سهم «الكل»: يشير لليسار. */
    Chev(listOf(El("M15 5.5 8.5 12l6.5 6.5"))),
    /** سهم الرجوع: يشير لليمين. */
    Back(listOf(El("M9 5.5l6.5 6.5L9 18.5"))),
    Down(listOf(El("M5.5 9l6.5 6.5L18.5 9"))),
    Plus(listOf(El("M12 5v14M5 12h14"))),
    Share(listOf(El("M12 3.5v11M8.3 7.2 12 3.5l3.7 3.7M6.5 11H6a1.5 1.5 0 0 0-1.5 1.5v6A1.5 1.5 0 0 0 6 20h12a1.5 1.5 0 0 0 1.5-1.5v-6A1.5 1.5 0 0 0 18 11h-.5"))),
    Trash(listOf(El("M4.5 7h15M9.5 7V4.8h5V7M6.5 7l.9 12.2a1 1 0 0 0 1 .8h7.2a1 1 0 0 0 1-.8L17.5 7M10 10.5v6M14 10.5v6"))),
    Album(listOf(El(r(4f, 8f, 16f, 12f, 2f)), El("M6.5 5h11"))),
    Mic(listOf(El(c(15f, 8.5f, 4.5f)), El("M11.8 11.7 4.6 18.9a1 1 0 0 0 0 1.4h0a1 1 0 0 0 1.4 0l7.2-7.2"))),
    PNext(listOf(El("M4 11h16M4 16h16M4 21h10"), El("M4 3.5v5l4-2.5z", fill = true))),
    PLast(listOf(El("M4 4h16M4 9h16M4 14h10"), El("M4 16.5v5l4-2.5z", fill = true))),
    AddPl(listOf(El("M4 6h12M4 11h12M4 16h7M17 14v7M13.5 17.5h7"))),
    Cal(listOf(El(r(4f, 5.5f, 16f, 14.5f, 2.5f)), El("M4 10h16M8.5 3.5v4M15.5 3.5v4"))),
    Clock(listOf(El(c(12f, 12f, 8.5f)), El("M12 7.5V12l3 2"))),
    Check(listOf(El("M5 12.5l4.5 4.5L19 7.5"))),
    X(listOf(El("M6.5 6.5l11 11M17.5 6.5l-11 11"))),
    Handle(listOf(El("M5 8h14M5 12h14M5 16h14"))),
    VolMin(listOf(El("M3.5 9.5h3L11 6v12l-4.5-3.5h-3z", fill = true, stroke = false))),
    VolMax(listOf(El("M3.5 9.5h3L11 6v12l-4.5-3.5h-3z", fill = true, stroke = false), El("M14.5 9a4.2 4.2 0 0 1 0 6M17.2 6.5a8 8 0 0 1 0 11"))),
    Person(listOf(El(c(12f, 8f, 4f)), El("M4.5 20a7.5 7.5 0 0 1 15 0"))),
    PList(listOf(El("M4 6h11M4 11h11M4 16h6"), El(c(16f, 18f, 2.5f)), El("M18.5 18V9.5l2.5-.8"))),
    Note(listOf(El("M9 18V6l11-2.2v12"), El(c(6.5f, 18f, 2.5f)), El(c(17.5f, 15.8f, 2.5f)))),
    Wave(listOf(El("M2.5 12c1-2.6 2-2.6 3 0s2 2.6 3 0 2-2.6 3 0 2 2.6 3 0 2-2.6 3 0 2 2.6 3 0"))),
    Gear(listOf(El(c(12f, 12f, 3f)), El("M12 2.8v2.4M12 18.8v2.4M21.2 12h-2.4M5.2 12H2.8M18.5 5.5l-1.7 1.7M7.2 16.8l-1.7 1.7M18.5 18.5l-1.7-1.7M7.2 7.2 5.5 5.5"))),
    Globe(listOf(El(c(12f, 12f, 8.5f)), El("M3.5 12h17M12 3.5c2.4 2.4 3.6 5.2 3.6 8.5s-1.2 6.1-3.6 8.5c-2.4-2.4-3.6-5.2-3.6-8.5S9.6 5.9 12 3.5z"))),
    Info(listOf(El(c(12f, 12f, 8.5f)), El("M12 11v5.5"), El(c(12f, 7.8f, 1f), fill = true, stroke = false))),
    Refresh(listOf(El("M19.5 12a7.5 7.5 0 1 1-2.2-5.3M19.5 4.5v4h-4"))),
    Edit(listOf(El("M5 19h4l10-10-4-4L5 15z"), El("M13.5 6.5l4 4"))),
    Up(listOf(El("M6 14.5l6-6 6 6"))),
    Folder(listOf(El("M3.5 7.5A2 2 0 0 1 5.5 5.5h4l2 2.2h7a2 2 0 0 1 2 2V17a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z"))),
}

private val vecCache = HashMap<Pair<Icon, Float>, ImageVector>()

private fun vector(icon: Icon, sw: Float): ImageVector = vecCache.getOrPut(icon to sw) {
    val b = ImageVector.Builder(icon.name, 24.dp, 24.dp, 24f, 24f)
    icon.els.forEach { e ->
        b.addPath(
            pathData = addPathNodes(e.d),
            fill = if (e.fill) SolidColor(Color.Black) else null,
            stroke = if (e.stroke) SolidColor(Color.Black) else null,
            strokeLineWidth = e.sw ?: sw,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    b.build()
}

@Composable
fun Ic(icon: Icon, tint: Color, size: Dp = 24.dp, modifier: Modifier = Modifier, stroke: Float = 1.9f) {
    val v = remember(icon, stroke) { vector(icon, stroke) }
    Image(
        painter = rememberVectorPainter(v),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size),
    )
}
