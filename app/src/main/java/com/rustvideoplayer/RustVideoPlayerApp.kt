package com.rustvideoplayer

import android.app.Application
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaMetadata
import com.google.android.exoplayer2.metadata.Metadata
import com.google.android.exoplayer2.metadata.id3.Id3Frame
import com.google.android.exoplayer2.metadata.id3.TextInformationFrame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class RustVideoPlayerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize ExoPlayer library
        com.google.android.exoplayer2.MediaItem.Companion.getDefaultMediaItemFactory()
        
        // Initialize Rust core (loads native library)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                com.rustvideoplayer.player.PlayerCore.init()
            } catch (e: Exception) {
                android.util.Log.e("RustVideoPlayer", "Failed to init Rust core", e)
            }
        }
    }
}
