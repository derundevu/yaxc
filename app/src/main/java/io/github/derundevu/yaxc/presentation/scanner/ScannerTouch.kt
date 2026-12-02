package io.github.derundevu.yaxc.presentation.scanner

import android.annotation.SuppressLint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import com.budiyev.android.codescanner.CodeScannerView
import kotlin.math.ln

internal const val MAX_SCANNER_ZOOM = 40
internal const val SCANNER_ZOOM_BUTTON_STEP = 5
private const val PINCH_ZOOM_SENSITIVITY = 25f

internal fun nextButtonZoom(currentZoom: Float, zoom: ScannerZoom): Float {
    val delta = when (zoom) {
        ScannerZoom.Less -> -SCANNER_ZOOM_BUTTON_STEP
        ScannerZoom.More -> SCANNER_ZOOM_BUTTON_STEP
    }
    return (currentZoom + delta).coerceIn(0f, MAX_SCANNER_ZOOM.toFloat())
}

internal fun nextPinchZoom(currentZoom: Float, scaleFactor: Float): Float {
    if (!scaleFactor.isFinite() || scaleFactor <= 0f) return currentZoom
    val delta = ln(scaleFactor.toDouble()).toFloat() * PINCH_ZOOM_SENSITIVITY
    return (currentZoom + delta).coerceIn(0f, MAX_SCANNER_ZOOM.toFloat())
}

internal fun CodeScannerView.onScannerTap(onTap: (MotionEvent) -> Unit) {
    onScannerGestures(onTap = onTap)
}

@SuppressLint("ClickableViewAccessibility") // Coordinate-based focus and pinch zoom supplement automatic focus.
internal fun CodeScannerView.onScannerGestures(
    onTap: (MotionEvent) -> Unit,
    onScaleStart: () -> Unit = {},
    onScale: (Float) -> Unit = {},
) {
    var scaling = false
    var multiTouchGesture = false
    val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                scaling = true
                onScaleStart()
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val factor = detector.scaleFactor
                if (factor.isFinite() && factor > 0f) {
                    onScale(factor)
                }
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                scaling = false
            }
        },
    ).apply { isQuickScaleEnabled = false }
    val tapDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(event: MotionEvent): Boolean = true

        override fun onSingleTapUp(event: MotionEvent): Boolean {
            if (!multiTouchGesture && !scaling && !scaleDetector.isInProgress) {
                onTap(event)
            }
            return true
        }
    }).apply { setOnDoubleTapListener(null) }

    // Only the preview's own events arrive here; the library's flash button is a child
    // and still receives its normal touch events. Do not block parent 1-finger scrolling.
    setOnTouchListener { _, event ->
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN) {
            multiTouchGesture = false
        }
        if (event.pointerCount > 1) {
            multiTouchGesture = true
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            parent?.requestDisallowInterceptTouchEvent(false)
        } else if (multiTouchGesture || scaling || scaleDetector.isInProgress) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        scaleDetector.onTouchEvent(event)
        if (!multiTouchGesture && !scaling && !scaleDetector.isInProgress && event.pointerCount == 1) {
            tapDetector.onTouchEvent(event)
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            scaling = false
            multiTouchGesture = false
        }
        true
    }
}
