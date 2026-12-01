package io.github.derundevu.yaxc.presentation.scanner

import android.annotation.SuppressLint
import android.view.GestureDetector
import android.view.MotionEvent
import com.budiyev.android.codescanner.CodeScannerView

@SuppressLint("ClickableViewAccessibility") // Coordinate-based focus supplements automatic focus.
internal fun CodeScannerView.onScannerTap(onTap: (MotionEvent) -> Unit) {
    val detector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(event: MotionEvent): Boolean = true

        override fun onSingleTapUp(event: MotionEvent): Boolean {
            onTap(event)
            return true
        }
    }).apply { setOnDoubleTapListener(null) }

    // Only the preview's own events arrive here; the library's flash button is a child
    // and still receives its normal touch events. Do not block parent scrolling.
    setOnTouchListener { _, event ->
        detector.onTouchEvent(event)
        true
    }
}
