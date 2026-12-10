package com.rustvideoplayer.player

import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewConfiguration
import androidx.core.view.ViewCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class PlayerGestureDetector(
    private val context: Context,
    private val onSeek: (Float) -> Unit, // delta -1 to 1
    private val onVolume: (Float) -> Unit, // delta -1 to 1
    private val onBrightness: (Float) -> Unit, // delta -1 to 1
    private val onDoubleTapLeft: () -> Unit,
    private val onDoubleTapRight: () -> Unit,
    private val onLongPress: () -> Unit,
    private val onPinchZoom: (Float) -> Unit, // scale factor
    private val onSingleTap: () -> Unit
) {
    private val gestureDetector: GestureDetector
    private val scaleGestureDetector: ScaleGestureDetector
    private val touchSlop: Float
    private var lastX = 0f
    private var lastY = 0f
    private var initialVolume = 0f
    private var initialBrightness = 0f
    private var isVolumeControl = false
    private var isBrightnessControl = false
    private var isSeeking = false
    private var longPressJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main)

    init {
        touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
        
        gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                lastX = e.x
                lastY = e.y
                startLongPress()
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                cancelLongPress()
                onSingleTap()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                cancelLongPress()
                if (e.x < ViewCompat.getWidth(e.getAction() as? android.view.View ?: return false) / 2) {
                    onDoubleTapLeft()
                } else {
                    onDoubleTapRight()
                }
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                onLongPress()
            }

            override fun onScroll(e1: MotionEvent, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                cancelLongPress()
                val deltaX = e2.x - lastX
                val deltaY = e2.y - lastY
                
                if (!isVolumeControl && !isBrightnessControl && !isSeeking) {
                    // Determine gesture type based on initial movement
                    if (abs(deltaX) > abs(deltaY)) {
                        if (abs(deltaX) > touchSlop) {
                            isSeeking = true
                        }
                    } else {
                        // Vertical - check left/right side for volume/brightness
                        if (lastX < ViewCompat.getWidth(e1.getAction() as? android.view.View ?: return false) / 2) {
                            if (abs(deltaY) > touchSlop) {
                                isBrightnessControl = true
                                initialBrightness = getScreenBrightness()
                            }
                        } else {
                            if (abs(deltaY) > touchSlop) {
                                isVolumeControl = true
                                initialVolume = getVolume()
                            }
                        }
                    }
                }
                
                if (isSeeking) {
                    val width = ViewCompat.getWidth(e1.getAction() as? android.view.View ?: return false)
                    onSeek(deltaX / width)
                } else if (isVolumeControl) {
                    val height = ViewCompat.getHeight(e1.getAction() as? android.view.View ?: return false)
                    onVolume(-deltaY / height)
                } else if (isBrightnessControl) {
                    val height = ViewCompat.getHeight(e1.getAction() as? android.view.View ?: return false)
                    onBrightness(-deltaY / height)
                }
                
                lastX = e2.x
                lastY = e2.y
                return true
            }

            override fun onFling(e1: MotionEvent, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                cancelLongPress()
                isSeeking = false
                isVolumeControl = false
                isBrightnessControl = false
                return false
            }
        })
        gestureDetector.isLongPressEnabled = true

        scaleGestureDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                onPinchZoom(detector.scaleFactor)
                return true
            }
        })
    }

    fun onTouchEvent(event: MotionEvent): Boolean {
        scaleGestureDetector.onTouchEvent(event)
        return gestureDetector.onTouchEvent(event)
    }

    private fun startLongPress() {
        longPressJob?.cancel()
        longPressJob = scope.launch {
            kotlinx.coroutines.delay(ViewConfiguration.getLongPressTimeout().toLong())
            // Long press handled by GestureDetector.onLongPress
        }
    }

    private fun cancelLongPress() {
        longPressJob?.cancel()
        isSeeking = false
        isVolumeControl = false
        isBrightnessControl = false
    }

    private fun getScreenBrightness(): Float {
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
        val layoutParams = android.view.WindowManager.LayoutParams()
        layoutParams.copyFrom((context as? android.app.Activity)?.window?.attributes ?: layoutParams)
        return layoutParams.screenBrightness
    }

    private fun getVolume(): Float {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        return audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() /
            audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
    }

    companion object {
        private fun abs(f: Float) = kotlin.math.abs(f)
    }
}