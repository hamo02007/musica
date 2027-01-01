package com.musiqa.app.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.musiqa.app.data.ArtRef
import com.musiqa.app.data.MediaRepo
import com.musiqa.app.data.RadioRepo
import com.musiqa.app.data.Store
import com.musiqa.app.data.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.media3.common.Player as M3

enum class Repeat { Off, All, One }

data class PState(
    val current: Track? = null,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val durationMs: Long = 0,
    val speed: Float = 1f,
)

/** قائمة الانتظار بأقسامها الثلاثة: «التالي» من المستخدم، ثم بقية السياق، ثم التشغيل التلقائي. */
data class QState(
    val history: List<Track> = emptyList(),
    val next: List<Track> = emptyList(),
    val ctx: List<Track> = emptyList(),
    val auto: List<Track> = emptyList(),
    val ctxName: String = "",
    val shuffle: Boolean = false,
    val repeat: Repeat = Repeat.Off,
    val autoplay: Boolean = true,
)

enum class Section { History, Next, Ctx, Auto }

@OptIn(UnstableApi::class)
object Player {
    private lateinit var appCtx: Context
    private var exo: ExoPlayer? = null
    private var fwd: ForwardingPlayer? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val main = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(PState())
    val state: StateFlow<PState> = _state.asStateFlow()
    private val _queue = MutableStateFlow(QState())
    val queue: StateFlow<QState> = _queue.asStateFlow()
    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val errors: SharedFlow<String> = _errors

    private var ctxOriginal: List<Track> = emptyList()

    /** يُستدعى بعد تحميل كل عنصر (تستخدمه الحلقات لاستئناف الموضع المحفوظ). */
    var onLoaded: ((Track) -> Unit)? = null

    fun init(ctx: Context) {
        if (exo != null) return
        appCtx = ctx.applicationContext
        val p = ExoPlayer.Builder(appCtx)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        p.addListener(object : M3.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = sync()
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == M3.STATE_ENDED) onEnded()
                sync()
            }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = sync()
            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) = sync()
            override fun onPlayerError(error: PlaybackException) {
                _errors.tryEmit(if (_state.value.current?.isLive == true) "تعذّر تشغيل المحطة" else "تعذّر تشغيل الملف")
                sync()
            }
        })
        exo = p
        fwd = object : ForwardingPlayer(p) {
            override fun getAvailableCommands(): M3.Commands = super.getAvailableCommands().buildUpon()
                .add(M3.COMMAND_SEEK_TO_NEXT).add(M3.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(M3.COMMAND_SEEK_TO_PREVIOUS).add(M3.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM).build()
            override fun isCommandAvailable(command: Int): Boolean = when (command) {
                M3.COMMAND_SEEK_TO_NEXT, M3.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                M3.COMMAND_SEEK_TO_PREVIOUS, M3.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                else -> super.isCommandAvailable(command)
            }
            override fun hasNextMediaItem() = true
            override fun hasPreviousMediaItem() = true
            override fun seekToNext() { next() }
            override fun seekToNextMediaItem() { next() }
            override fun seekToPrevious() { previous() }
            override fun seekToPreviousMediaItem() { previous() }
            override fun play() { if (_state.value.current != null) super.play() }
        }
    }

    fun sessionPlayer(ctx: Context): M3 {
        init(ctx)
        return fwd!!
    }

    private fun sync() {
        val p = exo ?: return
        _state.value = _state.value.copy(
            playing = p.isPlaying || (p.playWhenReady && p.playbackState == M3.STATE_BUFFERING),
            buffering = p.playbackState == M3.STATE_BUFFERING,
            durationMs = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: (_state.value.current?.durationMs ?: 0),
            speed = p.playbackParameters.speed,
        )
    }

    fun positionMs(): Long = exo?.currentPosition ?: 0
    fun bufferedMs(): Long = exo?.bufferedPosition ?: 0

    // ---------- سرعة التشغيل والتخطي (للبودكاست) ----------
    fun setSpeed(f: Float) {
        exo?.setPlaybackSpeed(f.coerceIn(.5f, 3f))
        sync()
    }

    fun skipBy(ms: Long) {
        val p = exo ?: return
        if (_state.value.current?.isLive == true) return
        val d = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: Long.MAX_VALUE
        p.seekTo((p.currentPosition + ms).coerceIn(0L, d))
    }

    fun pause() { exo?.pause() }

    // ---------- معاينة العنصر المجاور (لسحب الأغاني والمحطات) ----------
    /** العنصر الذي سيعمل عند «التالي»، أو null لو مفيش. */
    fun peekNext(): Track? {
        val q = _queue.value
        return q.next.firstOrNull()
            ?: q.ctx.firstOrNull()
            ?: (if (q.repeat == Repeat.All) ctxOriginal.firstOrNull() else null)
            ?: (if (q.autoplay) q.auto.firstOrNull() else null)
    }

    /** العنصر السابق الفعلي من السجل (أغنية أو محطة). */
    fun peekPrev(): Track? = _queue.value.history.lastOrNull()

    // ---------- الأوامر ----------
    fun playList(list: List<Track>, index: Int = 0, ctxName: String = "", shuffle: Boolean? = null) {
        if (list.isEmpty()) return
        val q = _queue.value
        val sh = shuffle ?: q.shuffle
        val i = index.coerceIn(0, list.lastIndex)
        val start = if (sh && shuffle == true) list.indices.random() else i
        val cur = list[start].fresh()
        val rest = (list.subList(start + 1, list.size) + if (_queue.value.repeat == Repeat.All) list.subList(0, start) else emptyList())
            .map { it.fresh() }
        ctxOriginal = list.map { it.fresh() }
        val hist = pushHistory(q.history, _state.value.current)
        _queue.value = q.copy(
            history = hist, ctx = if (sh) rest.shuffled() else rest, ctxName = ctxName, shuffle = sh,
            auto = emptyList(),
        )
        load(cur, true)
        refillAuto()
    }

    fun playTrack(t: Track, ctxName: String = "") = playList(listOf(t), 0, ctxName)

    fun toggle() {
        val p = exo ?: return
        if (_state.value.current == null) return
        if (p.playbackState == M3.STATE_ENDED) { p.seekTo(0); p.play(); return }
        if (p.playbackState == M3.STATE_IDLE) { p.prepare(); p.play(); return }
        if (p.playWhenReady) p.pause() else p.play()
    }

    fun seekTo(ms: Long) {
        val p = exo ?: return
        if (_state.value.current?.isLive == true) return
        p.seekTo(ms.coerceAtLeast(0))
    }

    fun next(auto: Boolean = false) {
        val q = _queue.value
        val cur = _state.value.current
        if (auto && q.repeat == Repeat.One && cur != null) { exo?.seekTo(0); exo?.play(); return }
        val hist = pushHistory(q.history, cur)
        when {
            q.next.isNotEmpty() -> { _queue.value = q.copy(history = hist, next = q.next.drop(1)); load(q.next.first(), true) }
            q.ctx.isNotEmpty() -> { _queue.value = q.copy(history = hist, ctx = q.ctx.drop(1)); load(q.ctx.first(), true) }
            q.repeat == Repeat.All && ctxOriginal.isNotEmpty() -> {
                val l = ctxOriginal.map { it.fresh() }.let { if (q.shuffle) it.shuffled() else it }
                _queue.value = q.copy(history = hist, ctx = l.drop(1)); load(l.first(), true)
            }
            q.autoplay && q.auto.isNotEmpty() -> { _queue.value = q.copy(history = hist, auto = q.auto.drop(1)); load(q.auto.first(), true) }
            else -> { exo?.pause(); exo?.seekTo(0); sync(); return }
        }
        refillAuto()
    }

    /** زر «السابق»: يرجع لأول الأغنية لو عدّت 3 ثوانٍ (المحطات المباشرة ترجع للسابقة دائمًا). */
    fun previous() {
        val p = exo ?: return
        val live = _state.value.current?.isLive == true
        if ((!live && p.currentPosition > 3000) || _queue.value.history.isEmpty()) { if (!live) p.seekTo(0); return }
        previousTrack()
    }

    /** الرجوع للعنصر السابق فعليًا بدون قاعدة الـ3 ثوانٍ (يُستخدم مع السحب). */
    fun previousTrack() {
        val q = _queue.value
        if (q.history.isEmpty()) { if (_state.value.current?.isLive != true) exo?.seekTo(0); return }
        val prev = q.history.last()
        val cur = _state.value.current
        _queue.value = q.copy(history = q.history.dropLast(1), ctx = listOfNotNull(cur?.fresh()) + q.ctx)
        load(prev.fresh(), true)
    }

    fun playNext(tracks: List<Track>) {
        if (_state.value.current == null) { playList(tracks); return }
        _queue.value = _queue.value.let { it.copy(next = tracks.map { t -> t.fresh() } + it.next) }
    }

    fun playLast(tracks: List<Track>) {
        if (_state.value.current == null) { playList(tracks); return }
        _queue.value = _queue.value.let { it.copy(next = it.next + tracks.map { t -> t.fresh() }) }
    }

    fun setShuffle(on: Boolean) {
        val q = _queue.value
        if (q.shuffle == on) return
        val ctx = if (on) q.ctx.shuffled() else {
            val remaining = q.ctx.map { it.key }.toSet()
            ctxOriginal.filter { it.key in remaining }.map { it.fresh() }
        }
        _queue.value = q.copy(shuffle = on, ctx = ctx)
    }

    fun cycleRepeat() {
        _queue.value = _queue.value.let { it.copy(repeat = Repeat.entries[(it.repeat.ordinal + 1) % 3]) }
    }

    fun setAutoplay(on: Boolean) {
        _queue.value = _queue.value.copy(autoplay = on)
        refillAuto()
    }

    fun clearHistory() { _queue.value = _queue.value.copy(history = emptyList()) }

    fun remove(sec: Section, uid: Long) {
        _queue.value = _queue.value.let { q ->
            when (sec) {
                Section.Next -> q.copy(next = q.next.filter { it.uid != uid })
                Section.Ctx -> q.copy(ctx = q.ctx.filter { it.uid != uid })
                Section.Auto -> q.copy(auto = q.auto.filter { it.uid != uid })
                Section.History -> q.copy(history = q.history.filter { it.uid != uid })
            }
        }
    }

    fun move(sec: Section, from: Int, to: Int) {
        fun <T> MutableList<T>.mv(a: Int, b: Int) { if (a in indices && b in indices && a != b) add(b, removeAt(a)) }
        _queue.value = _queue.value.let { q ->
            when (sec) {
                Section.Next -> q.copy(next = q.next.toMutableList().apply { mv(from, to) })
                Section.Ctx -> q.copy(ctx = q.ctx.toMutableList().apply { mv(from, to) })
                Section.Auto -> q.copy(auto = q.auto.toMutableList().apply { mv(from, to) })
                Section.History -> q
            }
        }
    }

    fun jumpTo(sec: Section, uid: Long) {
        val q = _queue.value
        val cur = _state.value.current
        var hist = pushHistory(q.history, cur)
        when (sec) {
            Section.History -> {
                val i = q.history.indexOfFirst { it.uid == uid }; if (i < 0) return
                val t = q.history[i]
                _queue.value = q.copy(history = q.history.take(i), ctx = q.history.drop(i + 1).map { it.fresh() } + listOfNotNull(cur?.fresh()) + q.ctx)
                load(t.fresh(), true); return
            }
            Section.Next -> {
                val i = q.next.indexOfFirst { it.uid == uid }; if (i < 0) return
                hist = hist + q.next.take(i)
                _queue.value = q.copy(history = hist.takeLast(100), next = q.next.drop(i + 1)); load(q.next[i], true)
            }
            Section.Ctx -> {
                val i = q.ctx.indexOfFirst { it.uid == uid }; if (i < 0) return
                hist = hist + q.next + q.ctx.take(i)
                _queue.value = q.copy(history = hist.takeLast(100), next = emptyList(), ctx = q.ctx.drop(i + 1)); load(q.ctx[i], true)
            }
            Section.Auto -> {
                val i = q.auto.indexOfFirst { it.uid == uid }; if (i < 0) return
                hist = hist + q.next + q.ctx + q.auto.take(i)
                _queue.value = q.copy(history = hist.takeLast(100), next = emptyList(), ctx = emptyList(), auto = q.auto.drop(i + 1)); load(q.auto[i], true)
            }
        }
        refillAuto()
    }

    // ---------- داخلي ----------
    private fun Track.fresh(): Track = copy()

    /** السجل يضم الأغاني والمحطات عشان السحب للخلف يرجع للمحطة السابقة كمان. */
    private fun pushHistory(h: List<Track>, t: Track?): List<Track> =
        if (t == null || h.lastOrNull()?.key == t.key && t.isLive) h else (h + t).takeLast(100)

    private fun load(t: Track, play: Boolean) {
        val p = exo ?: return
        val md = MediaMetadata.Builder()
            .setTitle(t.title).setArtist(t.artist).setAlbumTitle(t.album.ifBlank { null })
            .setIsPlayable(true)
            .apply {
                when (val a = t.art) {
                    is ArtRef.AlbumArt -> a.songUri?.let { setArtworkUri(Uri.parse("content://media/external/audio/albumart/${a.albumId}")) }
                    is ArtRef.Url -> setArtworkUri(Uri.parse(a.url))
                    else -> {}
                }
            }
            .build()
        val item = MediaItem.Builder().setMediaId(t.key).setUri(t.mediaUri).setMediaMetadata(md).build()
        _state.value = _state.value.copy(current = t, durationMs = t.durationMs)
        // الموسيقى والراديو بسرعة طبيعية دائمًا؛ الحلقات تحتفظ بالسرعة المختارة
        if (!t.key.startsWith("ep:")) p.setPlaybackSpeed(1f)
        p.setMediaItem(item)
        p.prepare()
        p.playWhenReady = play
        Store.notePlayed(t)
        t.song?.let { Store.noteRecent("al:${it.albumId}") }
        t.station?.let { st ->
            Store.noteRecent("st:${st.uuid}")
            scope.launch { RadioRepo.click(st.uuid) }
        }
        onLoaded?.invoke(t)
        sync()
    }

    private fun onEnded() {
        main.post { next(auto = true) }
    }

    private fun refillAuto() {
        val q = _queue.value
        val cur = _state.value.current ?: return
        val s = cur.song ?: return
        if (!q.autoplay || q.auto.size >= 6) return
        val lib = MediaRepo.lib.value
        if (lib.songs.size < 2) return
        val taken = (q.next + q.ctx + q.auto + listOf(cur)).map { it.key }.toSet()
        val pool = lib.songs.filter { "s:${it.id}" !in taken }
        val same = pool.filter { it.artist == s.artist || (s.genre != null && it.genre == s.genre) }.shuffled()
        val more = (same + pool.shuffled()).distinctBy { it.id }.take(10 - q.auto.size)
        _queue.value = q.copy(auto = q.auto + more.map { Track.of(it) })
    }
}
