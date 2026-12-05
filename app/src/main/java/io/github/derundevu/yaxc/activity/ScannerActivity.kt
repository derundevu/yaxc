package io.github.derundevu.yaxc.activity

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import com.budiyev.android.codescanner.AutoFocusMode
import com.budiyev.android.codescanner.CodeScanner
import com.budiyev.android.codescanner.CodeScannerView
import com.budiyev.android.codescanner.DecodeCallback
import com.budiyev.android.codescanner.ErrorCallback
import com.budiyev.android.codescanner.ScanMode
import com.google.zxing.BarcodeFormat
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.presentation.designsystem.YaxcAppTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.FeedbackKind
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcFeedbackState
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcMessageDialog
import io.github.derundevu.yaxc.presentation.scanner.MAX_SCANNER_ZOOM
import io.github.derundevu.yaxc.presentation.scanner.ScannerScreen
import io.github.derundevu.yaxc.presentation.scanner.ScannerZoom
import io.github.derundevu.yaxc.presentation.scanner.nextButtonZoom
import io.github.derundevu.yaxc.presentation.scanner.nextPinchZoom
import io.github.derundevu.yaxc.presentation.scanner.onScannerGestures

class ScannerActivity : AppCompatActivity() {

    private val feedback = YaxcFeedbackState()
    private var cameraError by mutableStateOf<String?>(null)
    private var codeScanner: CodeScanner? = null
    private var currentZoom = 0f
    private var zoomIndex by mutableIntStateOf(0)
    private var pinchErrorShown = false
    private var resumePeriodicFocus = false
    private val restoreFocus = Runnable { restorePeriodicFocus() }
    private val cameraPermission = registerForActivityResult(RequestPermission()) { granted ->
        if (!granted) {
            showCameraError(getString(R.string.scannerCameraPermissionDenied))
            return@registerForActivityResult
        }
        startScannerPreview()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.enableYaxcEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        cameraError = savedInstanceState?.getString(STATE_CAMERA_ERROR)
        val transferring = intent.getBooleanExtra(EXTRA_DEVICE_TRANSFER, false)
        val title = if (transferring) R.string.deviceTransferScan else R.string.scanQrCode

        setContent {
            YaxcAppTheme(feedback = feedback) {
                window.YaxcSystemBarAppearance()
                ScannerScreen(
                    title = title,
                    lead = if (transferring) R.string.deviceTransferScanHelp else R.string.scannerScreenLead,
                    onBack = ::finish,
                    onZoomRequested = ::requestZoom,
                    onScannerViewReady = ::setupScanner,
                    canZoomOut = zoomIndex > 0,
                    canZoomIn = zoomIndex < MAX_SCANNER_ZOOM,
                )
                cameraError?.let { message ->
                    YaxcMessageDialog(
                        title = getString(title),
                        message = message,
                        confirmLabel = getString(R.string.close),
                        onConfirm = ::finish,
                        onDismiss = ::finish,
                        kind = FeedbackKind.Error,
                    )
                }
            }
        }

        if (cameraError == null) ensureCameraPermission()
    }

    private fun setupScanner(scannerView: CodeScannerView) {
        if (codeScanner != null) return

        codeScanner = CodeScanner(this, scannerView).apply {
            camera = CodeScanner.CAMERA_BACK
            formats = listOf(BarcodeFormat.QR_CODE)
            autoFocusMode = AutoFocusMode.SAFE
            scanMode = ScanMode.SINGLE
            isAutoFocusEnabled = true
            isTouchFocusEnabled = false
            isFlashEnabled = false

            decodeCallback = DecodeCallback {
                runOnUiThread {
                    if (cameraError != null || isFinishing || isDestroyed) return@runOnUiThread
                    val intent = Intent().also { result ->
                        result.putExtra("link", it.text)
                    }
                    setResult(RESULT_OK, intent)
                    finish()
                }
            }
            errorCallback = ErrorCallback { error ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    val detail = error.message?.takeIf { it.isNotBlank() }
                        ?: getString(R.string.feedbackOperationFailed)
                    showCameraError(getString(R.string.scannerCameraError, detail))
                }
            }
        }

        scannerView.onScannerGestures(
            onTap = { tap -> focusAt(scannerView, tap) },
            onScaleStart = { pinchErrorShown = false },
            onScale = ::handlePinchScale,
        )
        startScannerPreview()
    }

    private fun requestZoom(zoom: ScannerZoom) {
        val target = nextButtonZoom(currentZoom, zoom)
        val targetIndex = kotlin.math.round(target).toInt()
        if (applyZoom(targetIndex, reportError = true)) {
            currentZoom = target
            zoomIndex = targetIndex
        }
    }

    private fun handlePinchScale(scaleFactor: Float) {
        if (!canUseCamera()) return
        val updated = nextPinchZoom(currentZoom, scaleFactor)
        val targetIndex = kotlin.math.round(updated).toInt()
        if (applyZoom(targetIndex, reportError = !pinchErrorShown)) {
            currentZoom = updated
            zoomIndex = targetIndex
        } else {
            pinchErrorShown = true
        }
    }

    private fun applyZoom(zoomIndex: Int, reportError: Boolean): Boolean {
        if (!canUseCamera()) return false
        val scanner = codeScanner ?: return false
        if (scanner.zoom == zoomIndex) return true
        return try {
            scanner.zoom = zoomIndex
            true
        } catch (_: RuntimeException) {
            if (reportError) {
                feedback.show(getString(R.string.scannerZoomError), FeedbackKind.Warning)
            }
            false
        }
    }

    private fun focusAt(view: CodeScannerView, tap: MotionEvent) {
        val scanner = codeScanner ?: return
        if (!canUseCamera() || !scanner.isPreviewActive) return

        // The library only accepts ACTION_DOWN. Forward one after a tap has been confirmed,
        // so scrolling and multi-touch don't trigger focus. The view bounds the focus area.
        val down = MotionEvent.obtain(tap)
        down.action = MotionEvent.ACTION_DOWN
        val wasAutoFocusing = scanner.isAutoFocusEnabled
        scanner.isTouchFocusEnabled = true
        try {
            view.onTouchEvent(down)
        } finally {
            scanner.isTouchFocusEnabled = false
            down.recycle()
        }

        // Focus inside the frame turns SAFE autofocus off. Fixed-focus cameras and taps
        // outside the frame don't change the autofocus state.
        if (wasAutoFocusing && !scanner.isAutoFocusEnabled) {
            resumePeriodicFocus = true
            window.decorView.postDelayed(restoreFocus, TOUCH_FOCUS_HOLD_MILLIS)
        }
    }

    private fun restorePeriodicFocus() {
        if (!resumePeriodicFocus) return
        resumePeriodicFocus = false
        codeScanner?.isAutoFocusEnabled = true
    }

    private fun releaseScanner() {
        window.decorView.removeCallbacks(restoreFocus)
        // Restore before releasing, which lets the library cancel a pending manual focus.
        restorePeriodicFocus()
        codeScanner?.releaseResources()
    }

    private fun showCameraError(message: String) {
        cameraError = message
        releaseScanner()
    }

    private fun ensureCameraPermission() {
        if (hasCameraPermission()) return
        cameraPermission.launch(Manifest.permission.CAMERA)
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun startScannerPreview() {
        window.decorView.post {
            if (canUseCamera()) codeScanner?.startPreview()
        }
    }

    private fun canUseCamera(): Boolean =
        cameraError == null &&
            !isFinishing &&
            !isDestroyed &&
            hasCameraPermission() &&
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_CAMERA_ERROR, cameraError)
        super.onSaveInstanceState(outState)
    }

    override fun onPause() {
        releaseScanner()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        startScannerPreview()
    }

    companion object {
        private const val STATE_CAMERA_ERROR = "camera_error"
        private const val EXTRA_DEVICE_TRANSFER = "device_transfer"
        private const val TOUCH_FOCUS_HOLD_MILLIS = 1_500L

        internal fun deviceTransferIntent(context: Context): Intent =
            Intent(context, ScannerActivity::class.java).putExtra(EXTRA_DEVICE_TRANSFER, true)
    }
}
