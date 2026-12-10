package com.rustvideoplayer.player

import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaFormat
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.audio.AudioAttributes
import com.google.android.exoplayer2.source.MediaSource
import com.google.android.exoplayer2.source.ProgressiveMediaSource
import com.google.android.exoplayer2.source.hls.HlsMediaSource
import com.google.android.exoplayer2.source.dash.DashMediaSource
import com.google.android.exoplayer2.source.rtsp.RtspMediaSource
import com.google.android.exoplayer2.upstream.DataSource
import com.google.android.exoplayer2.upstream.DefaultDataSourceFactory
import com.google.android.exoplayer2.upstream.DefaultHttpDataSourceFactory
import com.google.android.exoplayer2.util.Util
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Player engine that bridges between UI and playback core.
 * Uses ExoPlayer as primary with Rust/FFmpeg fallback for unsupported formats.
 */
class PlayerEngine(private val lifecycleOwner: LifecycleOwner) : LifecycleEventObserver {
    private val exoPlayer = ExoPlayer.Builder(lifecycleOwner as android.content.Context).build()
    private var rustPlayer: com.rustvideoplayer.player.PlayerEngine? = null
    private var useRustPlayer = false
    private val handler = Handler(Looper.getMainLooper())
    private var surface: Surface? = null
    private var surfaceTexture: SurfaceTexture? = null
    private val scope = CoroutineScope(Dispatchers.Default)
    private val playbackJob: Job? = null

    // State flows
    val state = MutableStateFlow(PlaybackState.Idle)
    val position = MutableStateFlow(0L)
    val duration = MutableStateFlow(0L)
    val speed = MutableStateFlow(1.0f)
    val volume = MutableStateFlow(1.0f)
    val buffering = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)
    val videoSize = MutableStateFlow(android.util.Size(0, 0))
    val audioTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    val subtitleTracks = MutableStateFlow<List<SubtitleTrack>>(emptyList())
    val selectedAudioTrack = MutableStateFlow(-1)
    val selectedSubtitleTrack = MutableStateFlow(-1)
    val subtitleDelay = MutableStateFlow(0L)
    val aspectRatio = MutableStateFlow(AspectRatio.Fit)

    init {
        lifecycleOwner.lifecycle.addObserver(this)
        setupExoPlayer()
        initRustPlayer()
    }

    private fun setupExoPlayer() {
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                state.value = when (playbackState) {
                    Player.STATE_IDLE -> PlaybackState.Idle
                    Player.STATE_BUFFERING -> PlaybackState.Buffering
                    Player.STATE_READY -> if (exoPlayer.playWhenReady) PlaybackState.Playing else PlaybackState.Paused
                    Player.STATE_ENDED -> PlaybackState.Completed
                    else -> PlaybackState.Idle
                }
            }

            override fun onPositionChanged(position: Long, reason: Int) {
                this@PlayerEngine.position.value = position
                duration.value = exoPlayer.duration
            }

            override fun onPlayerError(error: com.google.android.exoplayer2.PlaybackException) {
                this@PlayerEngine.error.value = error.message
                // Try Rust player as fallback
                if (!useRustPlayer) {
                    tryRustPlayerFallback()
                }
            }

            override fun onTracksChanged(trackGroups: com.google.android.exoplayer2.trackselection.TrackGroups?) {
                updateTrackInfo()
            }

            override fun onVideoSizeChanged(videoSize: com.google.android.exoplayer2.video.VideoSize) {
                this@PlayerEngine.videoSize.value = android.util.Size(videoSize.width, videoSize.height)
            }
        })

        exoPlayer.audioAttributes = AudioAttributes.DEFAULT
        exoPlayer.volume = volume.value
    }

    private fun initRustPlayer() {
        scope.launch {
            try {
                rustPlayer = com.rustvideoplayer.player.PlayerCore.createPlayerEngine()
                rustPlayer?.setCallbacks(object : com.rustvideoplayer.player.PlayerEngineCallbacks {
                    override fun onStateChanged(state: com.rustvideoplayer.player.PlayerState) {
                        handler.post { this@PlayerEngine.state.value = mapRustState(state) }
                    }

                    override fun onPositionChanged(position: Long, duration: Long) {
                        handler.post {
                            this@PlayerEngine.position.value = position
                            this@PlayerEngine.duration.value = duration
                        }
                    }

                    override fun onError(message: String) {
                        handler.post { this@PlayerEngine.error.value = message }
                    }

                    override fun onBuffering(buffering: Boolean) {
                        handler.post { this@PlayerEngine.buffering.value = buffering }
                    }

                    override fun onTracksUpdated() {
                        handler.post { updateRustTrackInfo() }
                    }
                })
            } catch (e: Exception) {
                Log.w("PlayerEngine", "Rust player not available", e)
            }
        }
    }

    private fun tryRustPlayerFallback() {
        if (rustPlayer != null && !useRustPlayer) {
            useRustPlayer = true
            // Re-open with Rust player
            val currentUri = exoPlayer.mediaItem?.mediaId
            if (currentUri != null) {
                exoPlayer.stop()
                open(currentUri)
            }
        }
    }

    fun open(uri: String, headers: Map<String, String> = emptyMap()) {
        error.value = null
        
        if (useRustPlayer && rustPlayer != null) {
            scope.launch {
                try {
                    rustPlayer!!.open(uri, if (headers.isEmpty()) null else headers)
                    rustPlayer!!.prepareAsync()
                } catch (e: Exception) {
                    handler.post { error.value = e.message }
                }
            }
        } else {
            val mediaItem = MediaItem.fromUri(uri)
                .buildUpon()
                .setHttpHeaders(headers)
                .build()
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    fun play() {
        if (useRustPlayer) {
            rustPlayer?.play()
        } else {
            exoPlayer.playWhenReady = true
        }
    }

    fun pause() {
        if (useRustPlayer) {
            rustPlayer?.pause()
        } else {
            exoPlayer.pause()
        }
    }

    fun seekTo(positionMs: Long) {
        if (useRustPlayer) {
            rustPlayer?.seek(positionMs)
        } else {
            exoPlayer.seekTo(positionMs)
        }
    }

    fun setSpeed(speed: Float) {
        this.speed.value = speed.coerceIn(0.25f, 4.0f)
        if (useRustPlayer) {
            rustPlayer?.setSpeed(this.speed.value)
        } else {
            exoPlayer.setPlaybackParameters(
                com.google.android.exoplayer2.PlaybackParameters(this.speed.value)
            )
        }
    }

    fun setVolume(volume: Float) {
        this.volume.value = volume.coerceIn(0f, 1f)
        if (useRustPlayer) {
            rustPlayer?.setVolume(this.volume.value)
        } else {
            exoPlayer.volume = this.volume.value
        }
    }

    fun setSurface(surface: Surface) {
        this.surface = surface
        if (useRustPlayer) {
            rustPlayer?.setSurface(surface.nativePtr)
        } else {
            exoPlayer.setVideoOutput(surface)
        }
    }

    fun setSurfaceTexture(texture: SurfaceTexture) {
        this.surfaceTexture = texture
        setSurface(Surface(texture))
    }

    fun selectAudioTrack(index: Int) {
        selectedAudioTrack.value = index
        if (useRustPlayer) {
            rustPlayer?.selectAudioTrack(index)
        } else {
            // ExoPlayer track selection
            val trackSelector = exoPlayer.trackSelector
            val params = trackSelector.parameters.buildUpon()
                .setSelectorForType(com.google.android.exoplayer2.trackselection.MappedTrackInfo.RendererSupport::class.java) { rendererSupport ->
                    // Custom selection logic
                }
                .build()
            trackSelector.setParameters(params)
        }
    }

    fun selectSubtitleTrack(index: Int) {
        selectedSubtitleTrack.value = index
        if (useRustPlayer) {
            rustPlayer?.selectSubtitleTrack(index)
        } else {
            // ExoPlayer subtitle selection
        }
    }

    fun setSubtitleDelay(delayMs: Long) {
        subtitleDelay.value = delayMs
        if (useRustPlayer) {
            rustPlayer?.setSubtitleDelay(delayMs)
        }
    }

    fun setSubtitleStyle(style: SubtitleStyle) {
        if (useRustPlayer) {
            rustPlayer?.setSubtitleStyle(mapSubtitleStyle(style))
        }
    }

    fun setAspectRatio(ratio: AspectRatio) {
        aspectRatio.value = ratio
        if (useRustPlayer) {
            rustPlayer?.setAspectRatio(mapAspectRatio(ratio))
        }
        // ExoPlayer aspect ratio handled in PlayerView
    }

    private fun updateTrackInfo() {
        // Update audio/subtitle tracks from ExoPlayer
    }

    private fun updateRustTrackInfo() {
        rustPlayer?.let { player ->
            audioTracks.value = player.getAudioTracks().map { mapAudioTrack(it) }
            subtitleTracks.value = player.getSubtitleTracks().map { mapSubtitleTrack(it) }
        }
    }

    private fun mapRustState(rustState: com.rustvideoplayer.player.PlayerState): PlaybackState {
        return when (rustState) {
            com.rustvideoplayer.player.PlayerState.Idle -> PlaybackState.Idle
            com.rustvideoplayer.player.PlayerState.Preparing -> PlaybackState.Buffering
            com.rustvideoplayer.player.PlayerState.Prepared -> PlaybackState.Paused
            com.rustvideoplayer.player.PlayerState.Playing -> PlaybackState.Playing
            com.rustvideoplayer.player.PlayerState.Paused -> PlaybackState.Paused
            com.rustvideoplayer.player.PlayerState.Buffering -> PlaybackState.Buffering
            com.rustvideoplayer.player.PlayerState.Completed -> PlaybackState.Completed
            com.rustvideoplayer.player.PlayerState.Error -> PlaybackState.Error
        }
    }

    private fun mapAudioTrack(track: com.rustvideoplayer.player.AudioTrack): AudioTrack {
        return AudioTrack(
            index = track.index,
            name = track.name,
            language = track.language,
            codec = track.codec,
            channels = track.channels,
            sampleRate = track.sampleRate
        )
    }

    private fun mapSubtitleTrack(track: com.rustvideoplayer.player.SubtitleTrack): SubtitleTrack {
        return SubtitleTrack(
            index = track.index,
            name = track.name,
            language = track.language,
            isExternal = track.isExternal,
            path = track.path
        )
    }

    private fun mapSubtitleStyle(style: SubtitleStyle): com.rustvideoplayer.player.SubtitleStyle {
        return com.rustvideoplayer.player.SubtitleStyle(
            fontSize = style.fontSize,
            fontColor = style.fontColor,
            outlineColor = style.outlineColor,
            backgroundColor = style.backgroundColor,
            bold = style.bold,
            italic = style.italic,
            alignment = style.alignment,
            marginV = style.marginV
        )
    }

    private fun mapAspectRatio(ratio: AspectRatio): com.rustvideoplayer.player.AspectRatio {
        return when (ratio) {
            AspectRatio.Fit -> com.rustvideoplayer.player.AspectRatio.Fit
            AspectRatio.Fill -> com.rustvideoplayer.player.AspectRatio.Fill
            AspectRatio.Crop -> com.rustvideoplayer.player.AspectRatio.Crop
            AspectRatio.Ratio16_9 -> com.rustvideoplayer.player.AspectRatio.Ratio16_9
            AspectRatio.Ratio4_3 -> com.rustvideoplayer.player.AspectRatio.Ratio4_3
        }
    }

    override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
        when (event) {
            Lifecycle.Event.ON_DESTROY -> release()
            Lifecycle.Event.ON_PAUSE -> if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) pause()
            else -> {}
        }
    }

    fun release() {
        exoPlayer.release()
        rustPlayer?.release()
        scope.cancel()
        lifecycleOwner.lifecycle.removeObserver(this)
    }

    companion object {
        fun create(lifecycleOwner: LifecycleOwner): PlayerEngine {
            return PlayerEngine(lifecycleOwner)
        }
    }
}

sealed interface PlaybackState {
    data class Idle : PlaybackState
    data class Preparing : PlaybackState
    data class Playing : PlaybackState
    data class Paused : PlaybackState
    data class Buffering : PlaybackState
    data class Completed : PlaybackState
    data class Error : PlaybackState
}

enum class AspectRatio { Fit, Fill, Crop, Ratio16_9, Ratio4_3 }

data class AudioTrack(
    val index: Int,
    val name: String,
    val language: String,
    val codec: String,
    val channels: Int,
    val sampleRate: Int
)

data class SubtitleTrack(
    val index: Int,
    val name: String,
    val language: String,
    val isExternal: Boolean,
    val path: String
)

data class SubtitleStyle(
    val fontSize: Float = 24f,
    val fontColor: Int = 0xFFFFFFFF,
    val outlineColor: Int = 0xFF000000,
    val backgroundColor: Int = 0x80000000,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val alignment: Int = 2,
    val marginV: Int = 20
)
