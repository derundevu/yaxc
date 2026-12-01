package io.github.derundevu.yaxc.presentation.scanner

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.YaxcThemeStyle
import io.github.derundevu.yaxc.testing.RegressionApplication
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
