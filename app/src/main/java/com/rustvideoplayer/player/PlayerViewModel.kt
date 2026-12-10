package com.rustvideoplayer.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.res.Configuration
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackStateCompat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaSessionCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PlayerViewModel(private val context: Context) : ViewModel() {
    private val playerEngine = PlayerEngine.create(this as LifecycleOwner)
    
    // Expose player state flows
    val state: StateFlow<PlaybackState> = playerEngine.state
    val position: StateFlow<Long> = playerEngine.position
    val duration: StateFlow<Long> = playerEngine.duration
    val speed: StateFlow<Float> = playerEngine.speed
    val volume: StateFlow<Float> = playerEngine.volume
    val buffering: StateFlow<Boolean> = playerEngine.buffering
    val error: StateFlow<String?> = playerEngine.error
    val videoSize: StateFlow<android.util.Size> = playerEngine.videoSize
    val audioTracks: StateFlow<List<AudioTrack>> = playerEngine.audioTracks
    val subtitleTracks: StateFlow<List<SubtitleTrack>> = playerEngine.subtitleTracks
    val selectedAudioTrack: StateFlow<Int> = playerEngine.selectedAudioTrack
    val selectedSubtitleTrack: StateFlow<Int> = playerEngine.selectedSubtitleTrack
    val subtitleDelay: StateFlow<Long> = playerEngine.subtitleDelay
    val aspectRatio: StateFlow<AspectRatio> = playerEngine.aspectRatio

    // UI state
    val showControls = MutableStateFlow(true)
    val controlsHideJob: MutableStateFlow<kotlinx.coroutines.Job?> = MutableStateFlow(null)
    val isLocked = MutableStateFlow(false)
    val sleepTimerEndTime = MutableStateFlow<Long?>(null)
    val isPiPMode = MutableStateFlow(false)

    fun openVideo(uri: Uri, headers: Map<String, String> = emptyMap()) {
        playerEngine.open(uri.toString(), headers)
        // Save position for resume
        savePlaybackPosition(uri.toString(), 0)
    }

    fun togglePlayPause() {
        when (state.value) {
            is PlaybackState.Playing -> playerEngine.pause()
            else -> playerEngine.play()
        }
    }

    fun seekTo(positionMs: Long) {
        playerEngine.seekTo(positionMs)
    }

    fun setSpeed(speed: Float) {
        playerEngine.setSpeed(speed)
    }

    fun setVolume(volume: Float) {
        playerEngine.setVolume(volume)
    }

    fun setSurface(surface: android.view.Surface) {
        playerEngine.setSurface(surface)
    }

    fun setSurfaceTexture(texture: android.graphics.SurfaceTexture) {
        playerEngine.setSurfaceTexture(texture)
    }

    fun selectAudioTrack(index: Int) {
        playerEngine.selectAudioTrack(index)
    }

    fun selectSubtitleTrack(index: Int) {
        playerEngine.selectSubtitleTrack(index)
    }

    fun setSubtitleDelay(delayMs: Long) {
        playerEngine.setSubtitleDelay(delayMs)
    }

    fun setSubtitleStyle(style: SubtitleStyle) {
        playerEngine.setSubtitleStyle(style)
    }

    fun setAspectRatio(ratio: AspectRatio) {
        playerEngine.setAspectRatio(ratio)
    }

    fun toggleControls() {
        showControls.value = !showControls.value
        if (showControls.value) {
            scheduleControlsHide()
        } else {
            controlsHideJob.value?.cancel()
        }
    }

    fun onUserInteraction() {
        if (!showControls.value) {
            showControls.value = true
        }
        scheduleControlsHide()
    }

    private fun scheduleControlsHide() {
        controlsHideJob.value?.cancel()
        controlsHideJob.value = viewModelScope.launch {
            kotlinx.coroutines.delay(3000)
            if (!isLocked.value) {
                showControls.value = false
            }
        }
    }

    fun setLocked(locked: Boolean) {
        isLocked.value = locked
        if (!locked) {
            scheduleControlsHide()
        }
    }

    fun setSleepTimer(minutes: Int) {
        val endTime = System.currentTimeMillis() + (minutes * 60 * 1000L)
        sleepTimerEndTime.value = endTime
        viewModelScope.launch {
            kotlinx.coroutines.delay(minutes * 60 * 1000L)
            if (sleepTimerEndTime.value == endTime) {
                playerEngine.pause()
                sleepTimerEndTime.value = null
            }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerEndTime.value = null
    }

    fun enterPictureInPicture() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(videoSize.value.width, videoSize.value.height))
                .build()
            (context as? android.app.Activity)?.enterPictureInPictureMode(params)
        }
    }

    fun onPiPModeChanged(isInPiP: Boolean) {
        isPiPMode.value = isInPiP
        if (isInPiP) {
            showControls.value = false
        }
    }

    fun savePlaybackPosition(uri: String, position: Long) {
        // Save to preferences/database for resume
        context.getSharedPreferences("playback", Context.MODE_PRIVATE)
            .edit()
            .putLong(uri, position)
            .apply()
    }

    fun getSavedPosition(uri: String): Long {
        return context.getSharedPreferences("playback", Context.MODE_PRIVATE)
            .getLong(uri, 0)
    }

    override fun onCleared() {
        super.onCleared()
        playerEngine.release()
    }

    // LifecycleOwner implementation for PlayerEngine
    override val lifecycle: androidx.lifecycle.Lifecycle
        get() = androidx.lifecycle.LifecycleRegistry(this).apply { handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_CREATE) }
}