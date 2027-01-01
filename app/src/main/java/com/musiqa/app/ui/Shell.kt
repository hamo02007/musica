package com.musiqa.app.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.musiqa.app.data.PerfMode
import com.musiqa.app.ui.components.AlertLayer
import com.musiqa.app.ui.components.Backdrop
import com.musiqa.app.ui.components.ContextMenuLayer
import com.musiqa.app.ui.components.HudLayer
import com.musiqa.app.ui.components.LocalBackdrop
import com.musiqa.app.ui.components.SheetLayer
import com.musiqa.app.ui.components.backdropSource
import com.musiqa.app.ui.nowplaying.NowPlayingLayer
import com.musiqa.app.ui.screens.AlbumPage
import com.musiqa.app.ui.screens.ArtistPage
import com.musiqa.app.ui.screens.HomeScreen
import com.musiqa.app.ui.screens.LibListPage
import com.musiqa.app.ui.screens.LibraryScreen
import com.musiqa.app.ui.screens.NewScreen
import com.musiqa.app.ui.screens.PlaylistPage
import com.musiqa.app.ui.screens.PodListPage
import com.musiqa.app.ui.screens.PodcastScreen
import com.musiqa.app.ui.screens.QuranPage
import com.musiqa.app.ui.screens.RadioScreen
import com.musiqa.app.ui.screens.SearchScreen
import com.musiqa.app.ui.screens.SeeAllPage
import com.musiqa.app.ui.screens.SettingsPage
import com.musiqa.app.ui.screens.ShowPage
import com.musiqa.app.ui.screens.SongPickerPage
import com.musiqa.app.ui.screens.StationsPage
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalFx
import com.musiqa.app.ui.theme.Motion

private data class Screen(val tab: Tab, val depth: Int, val route: Route?)

@Composable
fun Shell() {
    val c = LocalColors.current
    val fx = LocalFx.current
    val backdrop = remember { Backdrop() }
    val holder = rememberSaveableStateHolder()
    val stack = Ui.stack
    val screen = Screen(Ui.tab, stack.size, stack.lastOrNull())

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val p = Ui.npP
                    if (!fx.reduceMotion && p > 0f) {
                        val k = 1f - .08f * p
                        scaleX = k; scaleY = k
                        shape = RoundedCornerShape((14 * p).dp)
                        clip = true
                    }
                    renderEffect = if (Ui.menu != null && fx.perf == PerfMode.High && Build.VERSION.SDK_INT >= 31) BlurEffect(22f, 22f, TileMode.Clamp) else null
                }
                .background(c.bg)
                .backdropSource(backdrop),
        ) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    val dir = Ui.pushDir
                    if (fx.reduceMotion || dir == 0 || initialState.tab != targetState.tab) {
                        ContentTransform(fadeIn(tween(190)), fadeOut(tween(150)))
                    } else if (dir > 0) {
                        slideInHorizontally(Motion.push()) { -it } togetherWith slideOutHorizontally(Motion.push()) { it / 3 } + fadeOut(tween(300))
                    } else {
                        slideInHorizontally(Motion.push()) { it / 3 } + fadeIn(tween(200)) togetherWith slideOutHorizontally(Motion.push()) { -it }
                    }
                },
                contentKey = { "${it.tab}/${it.depth}/${it.route}" },
                label = "nav",
            ) { s ->
                holder.SaveableStateProvider("${s.tab}/${s.depth}/${s.route}") {
                    when (val r = s.route) {
                        null -> when (s.tab) {
                            Tab.Home -> HomeScreen()
                            Tab.New -> NewScreen()
                            Tab.Radio -> RadioScreen()
                            Tab.Podcast -> PodcastScreen()
                            Tab.Library -> LibraryScreen()
                            Tab.Search -> SearchScreen()
                        }
                        is Route.AlbumR -> AlbumPage(r.id)
                        is Route.ArtistR -> ArtistPage(r.name)
                        is Route.PlaylistR -> PlaylistPage(r.id)
                        is Route.SeeAll -> SeeAllPage(r.key, r.title)
                        is Route.Stations -> StationsPage(r.title, r.tag)
                        is Route.LibList -> LibListPage(r.kind)
                        Route.SettingsR -> SettingsPage()
                        is Route.PickSongs -> SongPickerPage(r.playlistId)
                        is Route.ShowR -> ShowPage(r)
                        is Route.PodList -> PodListPage(r.title, r.term, r.country)
                        Route.QuranR -> QuranPage()
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = Ui.npP * .5f }.background(Color.Black))
        CompositionLocalProvider(LocalBackdrop provides backdrop) { Chrome() }
        NowPlayingLayer()
        SheetLayer()
        ContextMenuLayer()
        AlertLayer()
        HudLayer()
    }
}
