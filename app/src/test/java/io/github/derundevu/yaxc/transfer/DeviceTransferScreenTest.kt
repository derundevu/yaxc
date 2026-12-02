package io.github.derundevu.yaxc.transfer

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.activity.DeviceTransferScreen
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
class DeviceTransferScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun portraitReceiveStacksQrAboveGuidanceInsideViewport() {
        assertReceiveLayout(expectedSideBySide = false)
    }

    @Test
    @Config(qualifiers = "en-rUS-w1024dp-h700dp-mdpi")
    fun landscapeTabletPlacesQrBesideGuidanceAndSplitsSelectPanes() {
        assertReceiveLayout(expectedSideBySide = true)
    }

    @Test
    @Config(qualifiers = "en-rUS-w1024dp-h700dp-mdpi")
    fun landscapeTabletSplitsSelectGroupsFromOptions() {
        val app = RuntimeEnvironment.getApplication()
        compose.setContent {
            YaxcTheme(YaxcThemeStyle.LightSlate) {
                DeviceTransferScreen(
                    state = sampleSelectState(),
                    canScan = true,
                    onBack = {},
                    onReceive = {},
                    onScan = {},
                    onSelectGroup = { _, _ -> },
                    onSelectSettings = {},
                    onSelectRouting = {},
                    onSend = {},
                )
            }
        }

        val groupBounds = compose.onNodeWithText("Provider Alpha").assertIsDisplayed().getUnclippedBoundsInRoot()
        val settingsBounds = compose.onNodeWithText(app.getString(R.string.deviceTransferSettings))
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Expected two-pane Select layout on wide tablet", settingsBounds.left > groupBounds.right)
        compose.onNodeWithText(app.getString(R.string.deviceTransferSend)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ru-rRU-w300dp-h520dp-mdpi")
    fun narrowRussianWindowKeepsHomeAndSelectActionsInsideViewport() {
        val app = RuntimeEnvironment.getApplication()
        compose.setContent {
            YaxcTheme(YaxcThemeStyle.MidnightBlue) {
                DeviceTransferScreen(
                    state = DeviceTransferState.Home,
                    canScan = true,
                    onBack = {},
                    onReceive = {},
                    onScan = {},
                    onSelectGroup = { _, _ -> },
                    onSelectSettings = {},
                    onSelectRouting = {},
                    onSend = {},
                )
            }
        }

        val viewport = compose.onRoot().getUnclippedBoundsInRoot()
        for (res in listOf(R.string.deviceTransferReceive, R.string.deviceTransferScan)) {
            val bounds = compose.onNodeWithText(app.getString(res)).assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue("Button $res overflowed narrow viewport", bounds.left >= viewport.left && bounds.right <= viewport.right)
        }
    }

    private fun assertReceiveLayout(expectedSideBySide: Boolean) {
        val app = RuntimeEnvironment.getApplication()
        val qr = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        try {
            compose.setContent {
                YaxcTheme(YaxcThemeStyle.LightSlate) {
                    DeviceTransferScreen(
                        state = DeviceTransferState.Receive(qr),
                        canScan = true,
                        onBack = {},
                        onReceive = {},
                        onScan = {},
                        onSelectGroup = { _, _ -> },
                        onSelectSettings = {},
                        onSelectRouting = {},
                        onSend = {},
                    )
                }
            }

            val viewport = compose.onRoot().getUnclippedBoundsInRoot()
            val qrBounds = compose.onNodeWithContentDescription(app.getString(R.string.deviceTransferQrDescription))
                .assertIsDisplayed().getUnclippedBoundsInRoot()
            val titleBounds = compose.onNodeWithText(app.getString(R.string.deviceTransferReceiveTitle))
                .assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue(qrBounds.left >= viewport.left && qrBounds.right <= viewport.right)
            if (expectedSideBySide) {
                assertTrue("Expected QR beside guidance on wide tablet", titleBounds.left > qrBounds.right)
            } else {
                assertTrue("Expected guidance below QR in portrait", titleBounds.top >= qrBounds.bottom)
            }
            assertTrue("Expected QR width <= 256dp", (qrBounds.right - qrBounds.left) <= 257.dp)
        } finally {
            qr.recycle()
        }
    }

    private fun sampleSelectState() = DeviceTransferState.Select(
        groups = listOf(TransferGroup(1L, "Provider Alpha", 4)),
        selection = TransferSelection(setOf(1L), settings = true, routing = false),
    )
}
