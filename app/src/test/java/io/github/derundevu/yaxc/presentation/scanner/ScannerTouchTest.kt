package io.github.derundevu.yaxc.presentation.scanner

import android.app.Activity
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import com.budiyev.android.codescanner.CodeScanner
import com.budiyev.android.codescanner.CodeScannerView
import io.github.derundevu.yaxc.testing.RegressionApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = RegressionApplication::class, sdk = [34], qualifiers = "en-rUS-mdpi")
class ScannerTouchTest {
    @Test
    fun previewFocusRequestsRequireACompletedSingleFingerTap() {
        val taps = mutableListOf<Pair<Float, Float>>()
        val view = preview { taps += it.x to it.y }

        val tap = SystemClock.uptimeMillis()
        view.send(tap, MotionEvent.ACTION_DOWN)
        assertTrue(taps.isEmpty())
        view.send(tap, MotionEvent.ACTION_UP)
        assertEquals(listOf(160f to 160f), taps)

        val drag = SystemClock.uptimeMillis()
        view.send(drag, MotionEvent.ACTION_DOWN)
        view.send(drag, MotionEvent.ACTION_MOVE, y = 240f)
        view.send(drag, MotionEvent.ACTION_UP, y = 240f)
        val cancelled = SystemClock.uptimeMillis()
        view.send(cancelled, MotionEvent.ACTION_DOWN)
        view.send(cancelled, MotionEvent.ACTION_CANCEL)

        val multitouch = SystemClock.uptimeMillis()
        view.send(multitouch, MotionEvent.ACTION_DOWN)
        view.sendSecondPointer(multitouch, MotionEvent.ACTION_POINTER_DOWN)
        view.sendSecondPointer(multitouch, MotionEvent.ACTION_POINTER_UP)
        view.send(multitouch, MotionEvent.ACTION_UP)
        assertEquals(listOf(160f to 160f), taps)

        val nextTap = SystemClock.uptimeMillis()
        view.send(nextTap, MotionEvent.ACTION_DOWN, x = 170f)
        view.send(nextTap, MotionEvent.ACTION_UP, x = 170f)
        assertEquals(listOf(160f to 160f, 170f to 160f), taps)
    }

    @Test
    fun scannerTorchButtonKeepsItsOwnTouchAction() {
        var taps = 0
        val view = preview { taps++ }
        // Don't open a camera: verify routing to the library's button, not torch hardware.
        val controller = Robolectric.buildActivity(Activity::class.java).setup().visible()
        try {
            val activity = controller.get()
            val root = FrameLayout(activity)
            root.addView(view, FrameLayout.LayoutParams(320, 320))
            activity.setContentView(root)
            shadowOf(Looper.getMainLooper()).idle()

            val scanner = CodeScanner(view.context, view)
            assertFalse(scanner.isFlashEnabled)

            val tap = SystemClock.uptimeMillis()
            view.send(tap, MotionEvent.ACTION_DOWN, x = 306f, y = 14f)
            view.send(tap, MotionEvent.ACTION_UP, x = 306f, y = 14f)
            shadowOf(Looper.getMainLooper()).idle()

            assertTrue(scanner.isFlashEnabled)
            assertEquals(0, taps)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun pinchGestureScalesWithoutTriggeringTapAndZoomHelperClampsSmoothly() {
        val zoomedOut = nextPinchZoom(0f, 1.5f)
        assertTrue("Expected pinch-out to increase zoom, was $zoomedOut", zoomedOut > 5f)
        val zoomedIn = nextPinchZoom(zoomedOut, 0.5f)
        assertEquals(0f, zoomedIn, 0.001f)
        assertEquals(MAX_SCANNER_ZOOM.toFloat(), nextPinchZoom(35f, 4f), 0.001f)
        assertEquals(8f, nextPinchZoom(8f, Float.NaN), 0.001f)

        var stepped = 0f
        repeat(20) { stepped = nextButtonZoom(stepped, ScannerZoom.More) }
        assertEquals(MAX_SCANNER_ZOOM.toFloat(), stepped, 0.001f)
        repeat(20) { stepped = nextButtonZoom(stepped, ScannerZoom.Less) }
        assertEquals(0f, stepped, 0.001f)

        val taps = mutableListOf<Pair<Float, Float>>()
        val scales = mutableListOf<Float>()
        val view = CodeScannerView(RuntimeEnvironment.getApplication()).apply {
            onScannerGestures(
                onTap = { taps += it.x to it.y },
                onScale = { scales += it },
            )
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            val size = View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY)
            measure(size, size)
            layout(0, 0, 640, 640)
        }

        val downTime = SystemClock.uptimeMillis()
        view.send(downTime, MotionEvent.ACTION_DOWN, x = 220f, y = 320f)
        view.sendTwoPointers(downTime, MotionEvent.ACTION_POINTER_DOWN, 220f, 420f)
        view.sendTwoPointers(downTime, MotionEvent.ACTION_MOVE, 160f, 480f)
        view.sendTwoPointers(downTime, MotionEvent.ACTION_MOVE, 100f, 540f)
        view.sendTwoPointers(downTime, MotionEvent.ACTION_POINTER_UP, 100f, 540f)
        view.send(downTime, MotionEvent.ACTION_UP, x = 100f, y = 320f)

        assertTrue("Expected pinch gesture to emit scale factors", scales.any { it > 1f })
        assertTrue("Pinch gesture must not emit focus taps", taps.isEmpty())
    }

    private fun CodeScannerView.sendTwoPointers(downTime: Long, action: Int, x0: Float, x1: Float) {
        val pointerAction = if (action == MotionEvent.ACTION_MOVE) {
            MotionEvent.ACTION_MOVE
        } else {
            action or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        }
        val event = MotionEvent.obtain(
            downTime,
            SystemClock.uptimeMillis(),
            pointerAction,
            2,
            Array(2) { index ->
                MotionEvent.PointerProperties().apply {
                    id = index
                    toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            },
            Array(2) { index ->
                MotionEvent.PointerCoords().apply {
                    x = if (index == 0) x0 else x1
                    y = 320f
                }
            },
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
        )
        dispatchAndRecycle(event)
    }

    private fun preview(onTap: (MotionEvent) -> Unit): CodeScannerView =
        CodeScannerView(RuntimeEnvironment.getApplication()).apply {
            onScannerTap(onTap)
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            val size = View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY)
            measure(size, size)
            layout(0, 0, 320, 320)
        }

    private fun CodeScannerView.send(downTime: Long, action: Int, x: Float = 160f, y: Float = 160f) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        dispatchAndRecycle(event)
    }

    private fun CodeScannerView.sendSecondPointer(downTime: Long, action: Int) {
        val event = MotionEvent.obtain(
            downTime,
            SystemClock.uptimeMillis(),
            action or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            2,
            Array(2) { index ->
                MotionEvent.PointerProperties().apply {
                    id = index
                    toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            },
            Array(2) { index ->
                MotionEvent.PointerCoords().apply { x = 160f + 32f * index; y = 160f }
            },
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
        )
        dispatchAndRecycle(event)
    }

    private fun CodeScannerView.dispatchAndRecycle(event: MotionEvent) {
        try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }
}
