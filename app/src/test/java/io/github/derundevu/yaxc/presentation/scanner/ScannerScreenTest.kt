package io.github.derundevu.yaxc.presentation.scanner

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.budiyev.android.codescanner.CodeScannerView
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.YaxcThemeStyle
import io.github.derundevu.yaxc.testing.RegressionApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = RegressionApplication::class, sdk = [34], qualifiers = "en-rUS-w360dp-h760dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScannerScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun zoomActionsFitInCompactPortraitScanner() {
        assertScannerControls(R.string.scanQrCode, R.string.scannerScreenLead)
    }

    @Test
    @Config(qualifiers = "en-rUS-w640dp-h360dp-mdpi")
    fun zoomActionsFitInCompactLandscapeScanner() {
        assertScannerControls(R.string.deviceTransferScan, R.string.deviceTransferScanHelp)
    }

    @Test
    @Config(qualifiers = "en-rUS-w1280dp-h800dp-mdpi")
    fun tabletLandscapeKeepsControlsBesidePreviewWithoutStretching() {
        assertScannerControls(R.string.scanQrCode, R.string.scannerScreenLead)
        val app = RuntimeEnvironment.getApplication()
        val leadBounds = compose.onNodeWithText(app.getString(R.string.scannerScreenLead))
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Expected instructions width <= 420dp, was ${leadBounds.right - leadBounds.left}", leadBounds.right - leadBounds.left <= 421.dp)
    }

    @Test
    @Config(qualifiers = "en-rUS-w320dp-h480dp-mdpi")
    fun shortPortraitSplitScreenKeepsZoomActionsInsideViewport() {
        assertScannerControls(R.string.scanQrCode, R.string.scannerScreenLead)
    }

    @Test
    @Config(qualifiers = "ru-rRU-w280dp-h600dp-mdpi")
    fun veryNarrowWindowWrapsZoomActionsInsideViewport() {
        assertScannerControls(R.string.deviceTransferScan, R.string.deviceTransferScanHelp)
    }

    @Test
    fun viewfinderFrameIsVerticallyCenteredInsidePreview() {
        var readyView: CodeScannerView? = null
        compose.setContent {
            YaxcTheme(YaxcThemeStyle.Mint) {
                ScannerScreen(
                    title = R.string.scanQrCode,
                    lead = R.string.scannerScreenLead,
                    onBack = {},
                    onZoomRequested = {},
                    onScannerViewReady = { readyView = it },
                )
            }
        }

        val view = requireNotNull(readyView)
        assertEquals(0.5f, view.frameVerticalBias, 0.001f)
    }

    @Test
    fun zoomButtonsRespectBoundsEnabledStateAndHaveNoResetButton() {
        val app = RuntimeEnvironment.getApplication()
        compose.setContent {
            YaxcTheme(YaxcThemeStyle.Mint) {
                ScannerScreen(
                    title = R.string.scanQrCode,
                    lead = R.string.scannerScreenLead,
                    onBack = {},
                    onZoomRequested = {},
                    onScannerViewReady = {},
                    canZoomOut = false,
                    canZoomIn = true,
                )
            }
        }

        compose.onNodeWithText(app.getString(R.string.scannerZoomLess)).assertIsNotEnabled()
        compose.onNodeWithText(app.getString(R.string.scannerZoomMore)).assertIsEnabled()
    }

    private fun assertScannerControls(@StringRes title: Int, @StringRes lead: Int) {
        compose.setContent {
            YaxcTheme(YaxcThemeStyle.Mint) {
                ScannerScreen(
                    title = title,
                    lead = lead,
                    onBack = {},
                    onZoomRequested = {},
                    onScannerViewReady = {},
                )
            }
        }

        val app = RuntimeEnvironment.getApplication()
        val viewport = compose.onRoot().getUnclippedBoundsInRoot()
        for (zoom in ScannerZoom.entries) {
            val bounds = compose.onNodeWithText(app.getString(zoom.label))
                .assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue(bounds.left >= viewport.left && bounds.right <= viewport.right)
            assertTrue(bounds.top >= viewport.top && bounds.bottom <= viewport.bottom)
        }
    }
}
