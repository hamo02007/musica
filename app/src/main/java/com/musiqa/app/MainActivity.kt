package com.musiqa.app

import android.Manifest
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.PerfMode
import com.musiqa.app.data.SpotifyAuth
import com.musiqa.app.data.Store
import com.musiqa.app.data.ThemeMode
import com.musiqa.app.data.Updater
import com.musiqa.app.player.PlaybackService
import com.musiqa.app.player.Player
import com.musiqa.app.ui.Route
import com.musiqa.app.ui.Shell
import com.musiqa.app.ui.Tab
import com.musiqa.app.ui.Ui
import com.musiqa.app.ui.components.Icon
import com.musiqa.app.ui.screens.PermissionBridge
import com.musiqa.app.ui.theme.Fonts
import com.musiqa.app.ui.theme.Haptics
import com.musiqa.app.ui.theme.MusiqaTheme
import com.musiqa.app.ui.theme.dimsFor
import com.musiqa.app.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var controller: ListenableFuture<MediaController>? = null
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        MediaRepo.start(this, hasAudioPermission())
    }

    private fun audioPermission(): String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

    private fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, audioPermission()) == PackageManager.PERMISSION_GRANTED

    private fun requestPermissions() {
        val perms = mutableListOf(audioPermission())
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        permLauncher.launch(perms.toTypedArray())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Fonts.load(this)
        Player.init(this)
        autoPerf()

        PermissionBridge.requester = { requestPermissions() }
        if (hasAudioPermission()) MediaRepo.start(this, true) else requestPermissions()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!Ui.back()) moveTaskToBack(true)
            }
        })

        val sysReduceMotion = runCatching {
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)

        setContent {
            val s by Store.settings.collectAsState()
            val dark = when (s.theme) {
                ThemeMode.Dark -> true
                ThemeMode.Light -> false
                ThemeMode.System -> isSystemInDarkTheme()
            }
            LaunchedEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            Haptics.enabled = s.haptics
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val density = LocalDensity.current
                    val insets = WindowInsets.safeDrawing
                    val top = with(density) { insets.getTop(this).toDp() }
                    val bottom = with(density) { insets.getBottom(this).toDp() }
                    MusiqaTheme(dark, s, sysReduceMotion, dimsFor(maxWidth, maxHeight, top, bottom)) {
                        Shell()
                    }
                }
            }
        }

        if (savedInstanceState == null) handleIntent(intent)

        // التحقق التلقائي من التحديثات (مرة يوميًا، إن كان مفعّلًا) وتنبيه خفيف عند توفر إصدار جديد
        Updater.autoCheckIfDue(this)
        uiScope.launch {
            Updater.state.first { it is Updater.St.Available }
            Ui.toast(Icon.Refresh, "يتوفر تحديث جديد من الإعدادات")
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** روابط الودجتس ورابط الرجوع من تسجيل الدخول بحساب Spotify. */
    private fun handleIntent(i: Intent?) {
        if (i == null) return
        val data = i.data
        when {
            data != null && data.scheme == "musiqa-login" -> SpotifyAuth.handleRedirect(data)
            i.action == Widgets.ACT_OPEN_ALBUM -> {
                val id = i.getLongExtra(Widgets.EXTRA_ALBUM, -1L)
                if (id >= 0) {
                    Ui.npOpen = false
                    Ui.pushDir = 0
                    Ui.tab = Tab.Library
                    Ui.push(Route.AlbumR(id))
                }
            }
            i.action == Widgets.ACT_OPEN_NP -> if (Player.state.value.current != null) Ui.npOpen = true
        }
    }

    /** على الأجهزة منخفضة الذاكرة يبدأ التطبيق بالوضع الخفيف، ما لم يختر المستخدم وضعًا بنفسه. */
    private fun autoPerf() {
        val s = Store.settings.value
        if (s.perfChosen) return
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val low = am.isLowRamDevice || mi.totalMem < 2_200_000_000L || Build.VERSION.SDK_INT < 31
        val want = if (low) PerfMode.Lite else PerfMode.Balanced
        if (s.perf != want) Store.updateSettings { it.copy(perf = want) }
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controller = MediaController.Builder(this, token).buildAsync()
    }

    override fun onStop() {
        controller?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onStop()
    }

    override fun onDestroy() {
        uiScope.cancel()
        super.onDestroy()
    }
}
