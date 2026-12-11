package com.rustvideoplayer.player

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import com.rustvideoplayer.RustVideoPlayerApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.player_core.SubtitleDocument
import java.util.Locale

data class TrackOption(
    val label: String,
    val group: Tracks.Group,
    val trackIndex: Int,
    val selected: Boolean
)

class PlayerViewModel(app: Application) : AndroidViewModel(app) {

    private val settings get() = getApplication<RustVideoPlayerApp>().settings

    val player: ExoPlayer = ExoPlayer.Builder(app).build()

    var title by mutableStateOf("")
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var buffering by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var speed by mutableFloatStateOf(1f)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var overlayText by mutableStateOf<String?>(null)
        private set

    var audioTracks by mutableStateOf<List<TrackOption>>(emptyList())
        private set
    var textTracks by mutableStateOf<List<TrackOption>>(emptyList())
        private set

    // Subtitle eksternal (.srt/.vtt) di-parse oleh Rust core
    var hasExternalSubtitle by mutableStateOf(false)
        private set
    var externalSubtitleName by mutableStateOf("")
        private set
    var cueText by mutableStateOf<String?>(null)
        private set
    var subtitleDelayMs by mutableLongStateOf(0L)
        private set

    /** Waktu (epoch ms) sleep timer habis, 0 = mati. */
    var sleepEndAtMs by mutableLongStateOf(0L)
        private set

    private var subtitleDoc: SubtitleDocument? = null
    private var currentUri: Uri? = null
    private var overlayJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            this@PlayerViewModel.isPlaying = isPlaying
            if (!isPlaying) savePosition()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            this@PlayerViewModel.buffering = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_READY) {
                val d = player.duration
                if (d > 0) this@PlayerViewModel.durationMs = d
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            this@PlayerViewModel.errorMessage = error.localizedMessage ?: error.errorCodeName
        }

        override fun onTracksChanged(tracks: Tracks) {
            rebuildTracks(tracks)
        }
    }

    init {
        player.addListener(listener)
        viewModelScope.launch {
            while (true) {
                delay(250)
                positionMs = player.currentPosition.coerceAtLeast(0L)
                val d = player.duration
                if (d > 0) durationMs = d

                val doc = subtitleDoc
                cueText = doc?.textAt(positionMs - subtitleDelayMs)

                if (sleepEndAtMs > 0L && System.currentTimeMillis() >= sleepEndAtMs) {
                    player.pause()
                    sleepEndAtMs = 0L
                    showOverlay("Sleep timer: paused")
                }
            }
        }
    }

    fun open(uri: Uri) {
        if (currentUri == uri) return
        currentUri = uri
        title = queryName(uri)
        errorMessage = null
        durationMs = 0L
        positionMs = 0L

        val saved = settings.getPosition(uri.toString())
        player.setMediaItem(MediaItem.fromUri(uri), if (saved > 5_000L) saved else 0L)
        player.prepare()
        player.playWhenReady = true
    }

    fun retry() {
        errorMessage = null
        player.prepare()
        player.playWhenReady = true
    }

    /** Dipanggil saat keluar dari layar player. */
    fun close() {
        savePosition()
        // currentUri harus null SEBELUM stop(): listener onIsPlayingChanged(false)
        // akan memanggil savePosition() dengan posisi 0 dan menghapus resume.
        currentUri = null
        player.stop()
        player.clearMediaItems()
        subtitleDoc = null
        hasExternalSubtitle = false
        cueText = null
        subtitleDelayMs = 0L
        sleepEndAtMs = 0L
        errorMessage = null
        isPlaying = false
        audioTracks = emptyList()
        textTracks = emptyList()
    }

    fun togglePlay() {
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
            player.play()
        }
    }

    fun pause() {
        player.pause()
    }

    fun seekTo(ms: Long) {
        val max = if (durationMs > 0) durationMs else Long.MAX_VALUE
        player.seekTo(ms.coerceIn(0L, max))
    }

    fun seekBy(deltaMs: Long) {
        seekTo(player.currentPosition + deltaMs)
        showOverlay(if (deltaMs >= 0) "+${deltaMs / 1000}s" else "${deltaMs / 1000}s")
    }

    fun setSpeed(value: Float) {
        speed = value.coerceIn(0.25f, 4f)
        player.setPlaybackSpeed(speed)
    }

    fun setSleepTimer(minutes: Int) {
        if (minutes <= 0) {
            sleepEndAtMs = 0L
            showOverlay("Sleep timer off")
        } else {
            sleepEndAtMs = System.currentTimeMillis() + minutes * 60_000L
            showOverlay("Sleep timer: $minutes min")
        }
    }

    fun adjustSubtitleDelay(deltaMs: Long) {
        subtitleDelayMs += deltaMs
    }

    fun showOverlay(text: String) {
        overlayText = text
        overlayJob?.cancel()
        overlayJob = viewModelScope.launch {
            delay(1200)
            overlayText = null
        }
    }

    // ---- Track selection -------------------------------------------------

    fun selectAudio(option: TrackOption) {
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    /** Pilih subtitle embedded. Subtitle eksternal otomatis dimatikan. */
    fun selectText(option: TrackOption) {
        clearExternalSubtitle()
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun disableSubtitles() {
        clearExternalSubtitle()
        setEmbeddedTextDisabled(true)
    }

    private fun setEmbeddedTextDisabled(disabled: Boolean) {
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, disabled)
            .build()
    }

    private fun clearExternalSubtitle() {
        subtitleDoc = null
        hasExternalSubtitle = false
        externalSubtitleName = ""
        cueText = null
    }

    fun loadExternalSubtitle(uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) { readText(uri) }
            if (text == null) {
                showOverlay("Can't read subtitle file")
                return@launch
            }
            val doc = withContext(Dispatchers.Default) { parseSafely(text) }
            if (doc == null || doc.cueCount().toInt() == 0) {
                showOverlay("No subtitle cues found")
                return@launch
            }
            subtitleDoc = doc
            hasExternalSubtitle = true
            externalSubtitleName = queryName(uri)
            subtitleDelayMs = 0L
            setEmbeddedTextDisabled(true)
            showOverlay("Subtitle loaded (${doc.cueCount()} cues)")
        }
    }

    private fun readText(uri: Uri): String? = try {
        getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        }
    } catch (e: Exception) {
        null
    }

    /** Kalau library native gagal dimuat, jangan crash — cukup tanpa subtitle eksternal. */
    private fun parseSafely(text: String): SubtitleDocument? = try {
        SubtitleDocument.parse(text)
    } catch (t: Throwable) {
        null
    }

    private fun rebuildTracks(tracks: Tracks) {
        val audio = mutableListOf<TrackOption>()
        val text = mutableListOf<TrackOption>()
        for (group in tracks.groups) {
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val format = group.getTrackFormat(i)
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> audio.add(
                        TrackOption(trackLabel(format, audio.size, "Audio", true), group, i, group.isTrackSelected(i))
                    )
                    C.TRACK_TYPE_TEXT -> text.add(
                        TrackOption(trackLabel(format, text.size, "Subtitle", false), group, i, group.isTrackSelected(i))
                    )
                }
            }
        }
        audioTracks = audio
        textTracks = text
    }

    private fun trackLabel(format: Format, index: Int, kind: String, withChannels: Boolean): String {
        val language = format.language
        val languageName = if (language != null && language != "und") {
            val display = Locale.forLanguageTag(language).displayLanguage
            if (display.isBlank()) language else display
        } else {
            null
        }
        var label = format.label ?: languageName ?: "$kind ${index + 1}"
        if (withChannels && format.channelCount > 0) {
            label += " (${format.channelCount}ch)"
        }
        return label
    }

    private fun queryName(uri: Uri): String {
        if (uri.scheme == "content") {
            try {
                getApplication<Application>().contentResolver
                    .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c ->
                        if (c.moveToFirst()) {
                            val name = c.getString(0)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
            } catch (e: Exception) {
                // fallback ke segmen terakhir path
            }
        }
        return uri.lastPathSegment ?: uri.toString()
    }

    fun savePosition() {
        val uri = currentUri ?: return
        val pos = player.currentPosition
        val dur = durationMs
        if (dur > 0 && pos > 5_000L && pos < dur - 5_000L) {
            settings.savePosition(uri.toString(), pos)
        } else {
            settings.clearPosition(uri.toString())
        }
    }

    override fun onCleared() {
        savePosition()
        player.removeListener(listener)
        player.release()
        super.onCleared()
    }
}
