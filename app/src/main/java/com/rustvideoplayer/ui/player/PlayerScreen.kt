package com.rustvideoplayer.ui.player

import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Build
import android.view.Surface
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderThumb
import androidx.compose.material3.SliderTrack
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.blendMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.awaitFirstDown
import androidx.compose.ui.input.pointer.awaitPointerEventScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.compose.requestSuccess
import coil3.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PlayerScreen(videoUri: Uri) {
    val viewModel: PlayerViewModel = viewModel(factory = PlayerViewModelFactory(videoUri))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val position by viewModel.position.collectAsStateWithLifecycle()
    val duration by viewModel.duration.collectAsStateWithLifecycle()
    val showControls by viewModel.showControls.collectAsStateWithLifecycle()
    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val speed by viewModel.speed.collectAsStateWithLifecycle()
    val volume by viewModel.volume.collectAsStateWithLifecycle()
    val buffering by viewModel.buffering.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val videoSize by viewModel.videoSize.collectAsStateWithLifecycle()
    val isPiPMode by viewModel.isPiPMode.collectAsStateWithLifecycle()

    var surfaceTexture by remember { mutableStateOf<SurfaceTexture?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showAudioTracks by remember { mutableStateOf(false) }
    var showSubtitleTracks by remember { mutableStateOf(false) }
    var showAspectRatio by remember { mutableStateOf(false) }

    LaunchedEffect(videoUri) {
        viewModel.openVideo(videoUri)
    }

    // Apply surface to player
    DisposableEffect(surfaceTexture, viewModel) {
        if (surfaceTexture != null) {
            viewModel.setSurfaceTexture(surfaceTexture)
        }
        onDispose { viewModel.setSurfaceTexture(null) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Video surface
        AndroidVideoSurface(
            modifier = Modifier.fillMaxSize(),
            onSurfaceTextureAvailable = { texture -> surfaceTexture = texture },
            onSurfaceTextureDestroyed = { surfaceTexture = null }
        )

        // Buffering indicator
        if (buffering) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                androidx.compose.material3.CircularProgressIndicator(color = Color.White)
            }
        }

        // Error overlay
        error?.let { msg ->
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(androidx.compose.material.icons.Icons.Filled.ErrorOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                    Text(msg, color = Color.White, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 16.dp, horizontal = 24.dp))
                    Button(onClick = { viewModel.openVideo(videoUri) }, modifier = Modifier.padding(top = 24.dp)) {
                        Text("Retry")
                    }
                }
            }
        }

        // Controls overlay
        AnimatedVisibility(visible = showControls && !isLocked) {
            PlayerControls(
                viewModel = viewModel,
                position = position,
                duration = duration,
                speed = speed,
                volume = volume,
                showSettings = { showSettings = true },
                showSpeed = { showSpeed = true },
                showAudioTracks = { showAudioTracks = true },
                showSubtitleTracks = { showSubtitleTracks = true },
                showAspectRatio = { showAspectRatio = true },
                toggleLock = { viewModel.setLocked(true) },
                enterPiP = { viewModel.enterPictureInPicture() },
                onTap = { viewModel.toggleControls() },
                onSeek = { delta -> viewModel.seekTo((position + (delta * duration)).coerceIn(0, duration)) }
            )
        }

        // Lock indicator
        AnimatedVisibility(visible = isLocked) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                Icon(androidx.compose.material.icons.Icons.Filled.Lock, contentDescription = "Screen locked", tint = Color.White, modifier = Modifier.size(48.dp))
            }
        }

        // Settings bottom sheet
        if (showSettings) {
            SettingsBottomSheet(
                viewModel = viewModel,
                onDismiss = { showSettings = false },
                showSpeed = { showSettings = false; showSpeed = true },
                showAudioTracks = { showSettings = false; showAudioTracks = true },
                showSubtitleTracks = { showSettings = false; showSubtitleTracks = true },
                showAspectRatio = { showSettings = false; showAspectRatio = true }
            )
        }

        // Speed bottom sheet
        if (showSpeed) {
            SpeedBottomSheet(currentSpeed = speed, onSpeedSelected = { viewModel.setSpeed(it); showSpeed = false })
        }

        // Audio tracks bottom sheet
        if (showAudioTracks) {
            TrackSelectionBottomSheet(
                title = "Audio Tracks",
                tracks = viewModel.audioTracks.value.map { it.name },
                selectedIndex = viewModel.selectedAudioTrack.value,
                onSelect = { viewModel.selectAudioTrack(it); showAudioTracks = false },
                onDismiss = { showAudioTracks = false }
            )
        }

        // Subtitle tracks bottom sheet
        if (showSubtitleTracks) {
            TrackSelectionBottomSheet(
                title = "Subtitle Tracks",
                tracks = viewModel.subtitleTracks.value.map { it.name },
                selectedIndex = viewModel.selectedSubtitleTrack.value,
                onSelect = { viewModel.selectSubtitleTrack(it); showSubtitleTracks = false },
                onDismiss = { showSubtitleTracks = false }
            )
        }

        // Aspect ratio bottom sheet
        if (showAspectRatio) {
            AspectRatioBottomSheet(currentRatio = viewModel.aspectRatio.value, onRatioSelected = { viewModel.setAspectRatio(it); showAspectRatio = false })
        }
    }
}

@Composable
fun AndroidVideoSurface(
    modifier: Modifier = Modifier,
    onSurfaceTextureAvailable: (SurfaceTexture) -> Unit,
    onSurfaceTextureDestroyed: () -> Unit
) {
    androidx.compose.ui.viewinterop.AndroidView(
        factory = { ctx ->
            android.view.TextureView(ctx).apply {
                surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        onSurfaceTextureAvailable(surface)
                    }
                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        onSurfaceTextureDestroyed()
                        return true
                    }
                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                }
            }
        },
        modifier = modifier
    )
}

@Composable
fun PlayerControls(
    viewModel: PlayerViewModel,
    position: Long,
    duration: Long,
    speed: Float,
    volume: Float,
    showSettings: () -> Unit,
    showSpeed: () -> Unit,
    showAudioTracks: () -> Unit,
    showSubtitleTracks: () -> Unit,
    showAspectRatio: () -> Unit,
    toggleLock: () -> Unit,
    enterPiP: () -> Unit,
    onTap: () -> Unit,
    onSeek: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Top bar
        TopAppBar(
            modifier = Modifier.fillMaxWidth(),
            title = { Text("Playing", color = Color.White, fontWeight = FontWeight.Medium) },
            navigationIcon = { IconButton(onClick = { /* navigate back */ }) { Icon(androidx.compose.material.icons.Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White) } },
            actions = {
                IconButton(onClick = enterPiP) { Icon(androidx.compose.material.icons.Icons.Filled.PictureInPicture, contentDescription = "PiP", tint = Color.White) }
                IconButton(onClick = toggleLock) { Icon(androidx.compose.material.icons.Icons.Filled.LockOpen, contentDescription = "Lock", tint = Color.White) }
                IconButton(onClick = showSettings) { Icon(androidx.compose.material.icons.Icons.Filled.Settings, contentDescription = "Settings", tint = Color.White) }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )

        androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))

        // Seek bar
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, bottom = 8.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(formatTime(position), color = Color.White, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
                Text(formatTime(duration), color = Color.White, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
            }
            Slider(
                value = if (duration > 0) position.toFloat() / duration else 0f,
                onValueChange = { onSeek(it) },
                onValueChangeFinished = { viewModel.seekTo((it * duration).toLong()) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.4f)
                )
            )
        }

        // Center controls
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.seekTo((position - 10000).coerceIn(0, duration)) }) {
                Icon(androidx.compose.material.icons.Icons.Filled.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(32.dp))
            }
            Card(
                onClick = { viewModel.togglePlayPause() },
                shape = RoundedCornerShape(1000.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier.size(64.dp)
            ) {
                Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        if (viewModel.state.value is PlayerViewModel.PlaybackState.Playing)
                            androidx.compose.material.icons.Icons.Filled.Pause
                        else
                            androidx.compose.material.icons.Icons.Filled.PlayArrow,
                        contentDescription = if (viewModel.state.value is PlayerViewModel.PlaybackState.Playing) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            IconButton(onClick = { viewModel.seekTo((position + 10000).coerceIn(0, duration)) }) {
                Icon(androidx.compose.material.icons.Icons.Filled.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(32.dp))
            }
        }

        // Bottom controls
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = showSpeed) { Icon(androidx.compose.material.icons.Icons.Filled.Speed, contentDescription = "Speed: ${speed}x", tint = Color.White) }
                IconButton(onClick = showAudioTracks) { Icon(androidx.compose.material.icons.Icons.Filled.AudioTrack, contentDescription = "Audio tracks", tint = Color.White) }
                IconButton(onClick = showSubtitleTracks) { Icon(androidx.compose.material.icons.Icons.Filled.ClosedCaption, contentDescription = "Subtitles", tint = Color.White) }
                IconButton(onClick = showAspectRatio) { Icon(androidx.compose.material.icons.Icons.Filled.AspectRatio, contentDescription = "Aspect ratio", tint = Color.White) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { viewModel.setVolume(if (volume > 0) 0f else 1f) }) {
                    Icon(if (volume > 0) androidx.compose.material.icons.Icons.Filled.VolumeUp else androidx.compose.material.icons.Icons.Filled.VolumeOff, contentDescription = "Volume", tint = Color.White)
                }
                Slider(
                    value = volume,
                    onValueChange = { viewModel.setVolume(it) },
                    modifier = Modifier.width(100.dp),
                    colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.4f))
                )
            }
        }
    }

    private fun formatTime(ms: Long): String {
        val totalSeconds = ms / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%02d:%02d".format(minutes, seconds)
    }
}

@Composable
fun SettingsBottomSheet(
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
    showSpeed: () -> Unit,
    showAudioTracks: () -> Unit,
    showSubtitleTracks: () -> Unit,
    showAspectRatio: () -> Unit
) {
    androidx.compose.material3.ModalBottomSheet(
        sheetState = remember { androidx.compose.material3.ModalBottomSheetState(androidx.compose.material3.ModalBottomSheetValue.Hidden) },
        sheetContent = {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Playback Settings", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
                Divider(modifier = Modifier.padding(vertical = 16.dp))
                ListItem(text = "Playback Speed", trailing = { Text("${viewModel.speed.value}x") }, onClick = { onDismiss(); showSpeed() })
                ListItem(text = "Audio Track", trailing = { 
                    val tracks = viewModel.audioTracks.value
                    if (tracks.isNotEmpty()) Text(tracks[viewModel.selectedAudioTrack.value.coerceIn(0, tracks.size - 1)].name) 
                }, onClick = { onDismiss(); showAudioTracks() })
                ListItem(text = "Subtitle Track", trailing = { 
                    val tracks = viewModel.subtitleTracks.value
                    if (tracks.isNotEmpty()) Text(tracks[viewModel.selectedSubtitleTrack.value.coerceIn(0, tracks.size - 1)].name) else Text("Off") 
                }, onClick = { onDismiss(); showSubtitleTracks() })
                ListItem(text = "Aspect Ratio", trailing = { Text(viewModel.aspectRatio.value.name) }, onClick = { onDismiss(); showAspectRatio() })
                ListItem(text = "Subtitle Delay", trailing = { Text("${viewModel.subtitleDelay.value}ms") }, onClick = { /* show delay picker */ })
                ListItem(text = "Sleep Timer", trailing = { Text("Off") }, onClick = { /* show sleep timer picker */ })
            }
        }
    )
}

@Composable
fun SpeedBottomSheet(currentSpeed: Float, onSpeedSelected: (Float) -> Unit) {
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f, 4.0f)
    androidx.compose.material3.ModalBottomSheet(
        sheetState = remember { androidx.compose.material3.ModalBottomSheetState(androidx.compose.material3.ModalBottomSheetValue.Hidden) },
        sheetContent = {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Playback Speed", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
                Divider(modifier = Modifier.padding(vertical = 16.dp))
                androidx.compose.foundation.lazy.list.LazyColumn {
                    items(speeds) { speed ->
                        ListItem(
                            text = "${speed}x",
                            selected = speed == currentSpeed,
                            onClick = { onSpeedSelected(speed) }
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun TrackSelectionBottomSheet(title: String, tracks: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(
        sheetState = remember { androidx.compose.material3.ModalBottomSheetState(androidx.compose.material3.ModalBottomSheetValue.Hidden) },
        sheetContent = {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) { Icon(androidx.compose.material.icons.Icons.Filled.Close, contentDescription = "Close") }
                }
                Divider(modifier = Modifier.padding(vertical = 16.dp))
                ListItem(text = "Off", selected = selectedIndex == -1, onClick = { onSelect(-1); onDismiss() })
                androidx.compose.foundation.lazy.list.LazyColumn {
                    itemsIndexed(tracks) { index, name ->
                        ListItem(text = name, selected = index == selectedIndex, onClick = { onSelect(index); onDismiss() })
                    }
                }
            }
        }
    )
}

@Composable
fun AspectRatioBottomSheet(currentRatio: PlayerViewModel.AspectRatio, onRatioSelected: (PlayerViewModel.AspectRatio) -> Unit) {
    val ratios = listOf(
        PlayerViewModel.AspectRatio.Fit,
        PlayerViewModel.AspectRatio.Fill,
        PlayerViewModel.AspectRatio.Crop,
        PlayerViewModel.AspectRatio.Ratio16_9,
        PlayerViewModel.AspectRatio.Ratio4_3
    )
    androidx.compose.material3.ModalBottomSheet(
        sheetState = remember { androidx.compose.material3.ModalBottomSheetState(androidx.compose.material3.ModalBottomSheetValue.Hidden) },
        sheetContent = {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Aspect Ratio", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
                Divider(modifier = Modifier.padding(vertical = 16.dp))
                androidx.compose.foundation.lazy.list.LazyColumn {
                    items(ratios) { ratio ->
                        ListItem(text = ratio.name, selected = ratio == currentRatio, onClick = { onRatioSelected(ratio) })
                    }
                }
            }
        }
    )
}

@Composable
fun ListItem(text: String, trailing: @Composable () -> Unit = {}, selected: Boolean = false, onClick: () -> Unit) {
    androidx.compose.material3.Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .background(if (selected) androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer else androidx.compose.material3.MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick),
        color = if (selected) androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer else androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    )
}

class PlayerViewModelFactory(private val videoUri: Uri) : androidx.lifecycle.ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel?> create(modelClass: Class<T>): T {
        return PlayerViewModel(modelClass.getDeclaredConstructor().newInstance().apply { /* context injection */ }) as T
    }
}