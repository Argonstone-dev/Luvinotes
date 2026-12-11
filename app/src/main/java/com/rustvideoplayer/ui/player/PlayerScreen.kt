package com.rustvideoplayer.ui.player

import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.rustvideoplayer.RustVideoPlayerApp
import com.rustvideoplayer.player.PlayerViewModel
import com.rustvideoplayer.ui.components.ChoiceDialog
import com.rustvideoplayer.ui.components.OptionRow
import com.rustvideoplayer.util.findActivity
import com.rustvideoplayer.util.formatTime
import kotlinx.coroutines.delay
import kotlin.math.abs

private enum class Dlg { None, Speed, Aspect, Audio, Subtitle, Sleep }

private val SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f)
private val SLEEP_MINUTES = listOf(0, 15, 30, 45, 60)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    uri: Uri,
    inPip: Boolean,
    onBack: () -> Unit,
    onEnterPip: () -> Unit
) {
    val vm: PlayerViewModel = viewModel()
    val context = LocalContext.current
    val activity = context.findActivity()
    val settings = (context.applicationContext as RustVideoPlayerApp).settings
    val lifecycleOwner = LocalLifecycleOwner.current

    var showControls by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(Dlg.None) }
    var resizeIndex by remember { mutableIntStateOf(0) }
    var landscape by remember { mutableStateOf(false) }
    var sliderDragging by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(0f) }

    val resizeModes = listOf(
        "Fit" to AspectRatioFrameLayout.RESIZE_MODE_FIT,
        "Fill" to AspectRatioFrameLayout.RESIZE_MODE_FILL,
        "Zoom" to AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    )

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) vm.loadExternalSubtitle(picked)
    }

    LaunchedEffect(uri) { vm.open(uri) }

    BackHandler(onBack = onBack)

    // Fullscreen immersive + layar tetap nyala selama di layar player
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            vm.close()
        }
    }

    // Pause kalau app masuk background (PiP tidak memicu ON_STOP)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                vm.pause()
                vm.savePosition()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Sembunyikan kontrol otomatis
    LaunchedEffect(showControls, vm.isPlaying, dialog) {
        if (showControls && vm.isPlaying && dialog == Dlg.None) {
            delay(4000)
            showControls = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = vm.player
                }
            },
            update = { view -> view.resizeMode = resizeModes[resizeIndex].second }
        )

        // Lapisan gesture: tap, double-tap, geser (seek / volume / brightness)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(locked) {
                    detectTapGestures(
                        onTap = { showControls = !showControls },
                        onDoubleTap = { offset ->
                            if (!locked) {
                                if (offset.x < size.width / 2) vm.seekBy(-10_000L) else vm.seekBy(10_000L)
                            }
                        }
                    )
                }
                .pointerInput(locked) {
                    if (locked) return@pointerInput
                    // 0 = belum ditentukan, 1 = seek, 2 = volume, 3 = brightness
                    var mode = 0
                    var startX = 0f
                    var accX = 0f
                    var accY = 0f
                    var startPos = 0L
                    var startVolume = 0f
                    var startBrightness = 0f
                    var pendingSeek = -1L
                    detectDragGestures(
                        onDragStart = { offset ->
                            mode = 0
                            startX = offset.x
                            accX = 0f
                            accY = 0f
                            pendingSeek = -1L
                            startPos = vm.player.currentPosition
                            startVolume = currentVolume(context)
                            startBrightness = currentBrightness(activity)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            accX += dragAmount.x
                            accY += dragAmount.y
                            if (mode == 0 && (abs(accX) > 24f || abs(accY) > 24f)) {
                                mode = if (abs(accX) > abs(accY)) {
                                    1
                                } else if (startX < size.width / 2) {
                                    3
                                } else {
                                    2
                                }
                            }
                            when (mode) {
                                1 -> {
                                    val max = if (vm.durationMs > 0) vm.durationMs else Long.MAX_VALUE
                                    val target = (startPos + (accX / size.width * 90_000f).toLong())
                                        .coerceIn(0L, max)
                                    pendingSeek = target
                                    vm.showOverlay(formatTime(target))
                                }
                                2 -> {
                                    val v = (startVolume - accY / size.height * 1.2f).coerceIn(0f, 1f)
                                    setVolume(context, v)
                                    vm.showOverlay("Volume ${(v * 100).toInt()}%")
                                }
                                3 -> {
                                    val b = (startBrightness - accY / size.height * 1.2f).coerceIn(0.02f, 1f)
                                    setBrightness(activity, b)
                                    vm.showOverlay("Brightness ${(b * 100).toInt()}%")
                                }
                            }
                        },
                        onDragEnd = {
                            if (mode == 1 && pendingSeek >= 0L) vm.seekTo(pendingSeek)
                            mode = 0
                        },
                        onDragCancel = { mode = 0 }
                    )
                }
        )

        // Subtitle eksternal (hasil parse Rust)
        val cue = vm.cueText
        if (cue != null) {
            Text(
                text = cue,
                color = Color.White,
                fontSize = settings.subtitleSize.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        bottom = if (showControls && !inPip && !locked) 120.dp else 32.dp
                    )
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }

        if (vm.buffering && vm.errorMessage == null) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        val overlay = vm.overlayText
        if (overlay != null && !inPip) {
            Text(
                text = overlay,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        val error = vm.errorMessage
        if (error != null && !inPip) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Playback error", color = Color.White)
                Text(error, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, textAlign = TextAlign.Center)
                Button(onClick = { vm.retry() }, modifier = Modifier.padding(top = 12.dp)) {
                    Text("Retry")
                }
            }
        }

        if (!inPip && showControls) {
            if (locked) {
                IconButton(
                    onClick = {
                        locked = false
                        vm.showOverlay("Unlocked")
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .safeDrawingPadding()
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50))
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = "Unlock", tint = Color.White)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f))
                        .safeDrawingPadding()
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Text(
                            text = vm.title,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Center controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { vm.seekBy(-10_000L) }, modifier = Modifier.size(56.dp)) {
                            Icon(Icons.Filled.Replay10, "Back 10 seconds", tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        IconButton(onClick = { vm.togglePlay() }, modifier = Modifier.size(72.dp)) {
                            Icon(
                                imageVector = if (vm.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (vm.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                        IconButton(onClick = { vm.seekBy(10_000L) }, modifier = Modifier.size(56.dp)) {
                            Icon(Icons.Filled.Forward10, "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                    }

                    // Bottom bar
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        val duration = vm.durationMs.coerceAtLeast(1L).toFloat()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatTime(if (sliderDragging) sliderValue.toLong() else vm.positionMs),
                                color = Color.White,
                                fontSize = 12.sp
                            )
                            Slider(
                                value = if (sliderDragging) sliderValue else vm.positionMs.toFloat().coerceIn(0f, duration),
                                onValueChange = {
                                    sliderDragging = true
                                    sliderValue = it
                                },
                                onValueChangeFinished = {
                                    vm.seekTo(sliderValue.toLong())
                                    sliderDragging = false
                                },
                                valueRange = 0f..duration,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                            )
                            Text(text = formatTime(vm.durationMs), color = Color.White, fontSize = 12.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                locked = true
                                showControls = true
                                vm.showOverlay("Locked")
                            }) {
                                Icon(Icons.Filled.Lock, "Lock", tint = Color.White)
                            }
                            TextButton(onClick = { dialog = Dlg.Speed }) {
                                Text(speedLabel(vm.speed), color = Color.White)
                            }
                            IconButton(onClick = { dialog = Dlg.Aspect }) {
                                Icon(Icons.Filled.AspectRatio, "Aspect ratio", tint = Color.White)
                            }
                            IconButton(onClick = { dialog = Dlg.Audio }) {
                                Icon(Icons.Filled.Audiotrack, "Audio tracks", tint = Color.White)
                            }
                            IconButton(onClick = { dialog = Dlg.Subtitle }) {
                                Icon(Icons.Filled.Subtitles, "Subtitles", tint = Color.White)
                            }
                            IconButton(onClick = { dialog = Dlg.Sleep }) {
                                Icon(Icons.Filled.Timer, "Sleep timer", tint = Color.White)
                            }
                            IconButton(onClick = {
                                landscape = !landscape
                                activity?.requestedOrientation = if (landscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                }
                            }) {
                                Icon(Icons.Filled.ScreenRotation, "Rotate", tint = Color.White)
                            }
                            IconButton(onClick = onEnterPip) {
                                Icon(Icons.Filled.PictureInPictureAlt, "Picture in picture", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    when (dialog) {
        Dlg.None -> Unit

        Dlg.Speed -> ChoiceDialog(
            title = "Playback speed",
            options = SPEEDS.map { speedLabel(it) },
            selectedIndex = SPEEDS.indexOf(vm.speed),
            onSelect = {
                vm.setSpeed(SPEEDS[it])
                dialog = Dlg.None
            },
            onDismiss = { dialog = Dlg.None }
        )

        Dlg.Aspect -> ChoiceDialog(
            title = "Aspect ratio",
            options = resizeModes.map { it.first },
            selectedIndex = resizeIndex,
            onSelect = {
                resizeIndex = it
                dialog = Dlg.None
            },
            onDismiss = { dialog = Dlg.None }
        )

        Dlg.Audio -> {
            if (vm.audioTracks.isEmpty()) {
                AlertDialog(
                    onDismissRequest = { dialog = Dlg.None },
                    title = { Text("Audio tracks") },
                    text = { Text("No selectable audio tracks.") },
                    confirmButton = { TextButton(onClick = { dialog = Dlg.None }) { Text("Close") } }
                )
            } else {
                ChoiceDialog(
                    title = "Audio tracks",
                    options = vm.audioTracks.map { it.label },
                    selectedIndex = vm.audioTracks.indexOfFirst { it.selected },
                    onSelect = {
                        vm.selectAudio(vm.audioTracks[it])
                        dialog = Dlg.None
                    },
                    onDismiss = { dialog = Dlg.None }
                )
            }
        }

        Dlg.Subtitle -> AlertDialog(
            onDismissRequest = { dialog = Dlg.None },
            title = { Text("Subtitles") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OptionRow(
                        label = "Off",
                        selected = !vm.hasExternalSubtitle && vm.textTracks.none { it.selected }
                    ) {
                        vm.disableSubtitles()
                        dialog = Dlg.None
                    }
                    vm.textTracks.forEach { track ->
                        OptionRow(
                            label = track.label,
                            selected = !vm.hasExternalSubtitle && track.selected
                        ) {
                            vm.selectText(track)
                            dialog = Dlg.None
                        }
                    }
                    if (vm.hasExternalSubtitle) {
                        OptionRow(label = "File: ${vm.externalSubtitleName}", selected = true) { }
                    }
                    TextButton(onClick = {
                        dialog = Dlg.None
                        subtitlePicker.launch(arrayOf("*/*"))
                    }) {
                        Text("Load subtitle file (.srt / .vtt)")
                    }
                    if (vm.hasExternalSubtitle) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Delay: ${vm.subtitleDelayMs} ms", modifier = Modifier.weight(1f))
                            TextButton(onClick = { vm.adjustSubtitleDelay(-500L) }) { Text("-0.5s") }
                            TextButton(onClick = { vm.adjustSubtitleDelay(500L) }) { Text("+0.5s") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = Dlg.None }) { Text("Close") } }
        )

        Dlg.Sleep -> ChoiceDialog(
            title = "Sleep timer",
            options = SLEEP_MINUTES.map { if (it == 0) "Off" else "$it minutes" },
            selectedIndex = if (vm.sleepEndAtMs == 0L) 0 else -1,
            onSelect = {
                vm.setSleepTimer(SLEEP_MINUTES[it])
                dialog = Dlg.None
            },
            onDismiss = { dialog = Dlg.None }
        )
    }
}

private fun speedLabel(speed: Float): String =
    if (speed % 1f == 0f) "${speed.toInt()}x" else "${speed}x"

private fun currentVolume(context: Context): Float {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    return am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
}

private fun setVolume(context: Context, fraction: Float) {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    am.setStreamVolume(AudioManager.STREAM_MUSIC, (fraction * max).toInt().coerceIn(0, max), 0)
}

private fun currentBrightness(activity: android.app.Activity?): Float {
    val value = activity?.window?.attributes?.screenBrightness ?: -1f
    // -1 = ikut sistem; pakai 0.5 sebagai titik awal
    return if (value < 0f) 0.5f else value
}

private fun setBrightness(activity: android.app.Activity?, value: Float) {
    val window = activity?.window ?: return
    val attrs = window.attributes
    attrs.screenBrightness = value
    window.attributes = attrs
}
