package com.musiqa.app.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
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
import com.musiqa.app.ui.screens.SettingsHub
import com.musiqa.app.ui.screens.SettingsPage
import com.musiqa.app.ui.screens.ShowPage
import com.musiqa.app.ui.screens.SongPickerPage
import com.musiqa.app.ui.screens.StationsPage
import com.musiqa.app.ui.theme.Hap
import com.musiqa.app.ui.theme.Haptics
import com.musiqa.app.ui.theme.LocalColors
import com.musiqa.app.ui.theme.LocalFx
import com.musiqa.app.ui.theme.Motion
import kotlin.math.abs

private data class Screen(val tab: Tab, val depth: Int, val route: Route?)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Shell() {
    val ctx = LocalContext.current
    remember { LookStore.init(ctx); true }
    val look by LookStore.look.collectAsState()
    val c = LocalColors.current
    val fx = LocalFx.current
    val backdrop = remember { Backdrop() }
    val holder = rememberSaveableStateHolder()
    val tabs = look.tabs
    val tabsNow = rememberUpdatedState(tabs)
    val swipeOn = rememberUpdatedState(look.swipeTabs)

    // لو التبويب الحالي اتشال من الشريط نرجع لأول تبويب
    LaunchedEffect(tabs) {
        if (Ui.tab != Tab.Search && Ui.tab !in tabs) { Ui.pushDir = 0; Ui.tab = tabs.first() }
    }

    val pager = rememberPagerState(initialPage = tabs.indexOf(Ui.tab).coerceAtLeast(0)) { tabsNow.value.size }

    // الشريط ← الصفحات: الضغط على تبويب يحرّك الصفحات فعليًا في اتجاهه
    LaunchedEffect(Ui.tab, tabs) {
        val i = tabs.indexOf(Ui.tab)
        if (i >= 0 && i != pager.currentPage) {
            if (fx.reduceMotion || abs(i - pager.currentPage) > 2) pager.scrollToPage(i)
            else pager.animateScrollToPage(i, animationSpec = spring(dampingRatio = 1f, stiffness = 420f))
        }
    }
    // الصفحات ← الشريط: السحب يغيّر التبويب عند الاستقرار
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { p ->
            val t = tabsNow.value.getOrNull(p) ?: return@collect
            if (Ui.tab != t && Ui.tab != Tab.Search) {
                Ui.pushDir = 0
                Ui.tab = t
                Ui.chromeMin = false
                Haptics.fire(ctx, Hap.Light)
            }
        }
    }
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage + pager.currentPageOffsetFraction }.collect { Ui.pagerPos = it } }
    LaunchedEffect(pager) { snapshotFlow { pager.isScrollInProgress }.collect { Ui.pagerMoving = it } }

    val canSwipe by remember {
        derivedStateOf {
            val t = tabsNow.value.getOrNull(pager.currentPage)
            swipeOn.value && !Ui.searchActive && !Ui.npOpen && Ui.npP == 0f && Ui.menu == null &&
                (t == null || (Ui.stacks[t] ?: emptyList()).isEmpty())
        }
    }

    CompositionLocalProvider(LocalLook provides look) {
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
                if (Ui.tab == Tab.Search) {
                    TabHost(Tab.Search, holder)
                } else {
                    HorizontalPager(
                        state = pager,
                        modifier = Modifier.fillMaxSize(),
                        beyondViewportPageCount = 0,
                        userScrollEnabled = canSwipe,
                        key = { tabsNow.value.getOrNull(it)?.name ?: "p$it" },
                    ) { page ->
                        val t = tabsNow.value.getOrNull(page) ?: return@HorizontalPager
                        Box(
                            Modifier.fillMaxSize().graphicsLayer {
                                if (!fx.reduceMotion) {
                                    val f = abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                                    val k = 1f - .05f * f
                                    scaleX = k; scaleY = k
                                    alpha = 1f - .35f * f
                                }
                            },
                        ) { TabHost(t, holder) }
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
}

/** مكدّس صفحات تبويب واحد مع انتقالات الدفع والرجوع. */
@Composable
private fun TabHost(tab: Tab, holder: SaveableStateHolder) {
    val fx = LocalFx.current
    val stack = Ui.stacks[tab] ?: emptyList()
    val screen = Screen(tab, stack.size, stack.lastOrNull())
    AnimatedContent(
        targetState = screen,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            val dir = Ui.pushDir
            if (fx.reduceMotion || dir == 0) {
                ContentTransform(fadeIn(tween(190)), fadeOut(tween(150)))
            } else if (dir > 0) {
                slideInHorizontally(Motion.push()) { -it } togetherWith slideOutHorizontally(Motion.push()) { it / 3 } + fadeOut(tween(300))
            } else {
                slideInHorizontally(Motion.push()) { it / 3 } + fadeIn(tween(200)) togetherWith slideOutHorizontally(Motion.push()) { -it }
            }
        },
        contentKey = { "${it.tab}/${it.depth}/${it.route}" },
        label = "nav-${tab.name}",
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
                is Route.SeeAll -> if (r.key == GENERAL_SETTINGS_KEY) SettingsPage() else SeeAllPage(r.key, r.title)
                is Route.Stations -> StationsPage(r.title, r.tag)
                is Route.LibList -> LibListPage(r.kind)
                Route.SettingsR -> SettingsHub()
                is Route.PickSongs -> SongPickerPage(r.playlistId)
                is Route.ShowR -> ShowPage(r)
                is Route.PodList -> PodListPage(r.title, r.term, r.country)
                Route.QuranR -> QuranPage()
            }
        }
    }
}
