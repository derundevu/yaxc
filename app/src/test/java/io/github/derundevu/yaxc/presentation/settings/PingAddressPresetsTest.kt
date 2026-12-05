package io.github.derundevu.yaxc.presentation.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.helper.PingAddressPresets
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
import java.net.URI

@RunWith(RobolectricTestRunner::class)
@Config(application = RegressionApplication::class, sdk = [34], qualifiers = "w360dp-h760dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PingAddressPresetsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun catalogUsesHttpsAndFallbackUsesAnIndependentProvider() {
        val cloudflareUrl = "https://cp.cloudflare.com/generate_204"
        for (preset in PingAddressPresets.popular) {
            val uri = URI(preset.url)
            assertEquals("https", uri.scheme)
            assertTrue(!uri.host.isNullOrEmpty())
            val expected = if (preset.id == "cloudflare") PingAddressPresets.DEFAULT_URL else cloudflareUrl
            assertEquals(expected, PingAddressPresets.fallbackFor(uri))
        }
        for (host in listOf("cloudflare.com", "CP.CloudFlare.com.", "dns.cloudflare-dns.com", "cloudflare-dns.com")) {
            assertEquals(PingAddressPresets.DEFAULT_URL, PingAddressPresets.fallbackFor(URI("https://$host/test")))
        }
        for (host in listOf("notcloudflare.com", "cloudflare.com.example.org", "127.0.0.1")) {
            assertEquals(cloudflareUrl, PingAddressPresets.fallbackFor(URI("https://$host/test")))
        }
    }

    @Test
    fun choosingPresetUpdatesOnlyTheDraftAndManualEditShowsCustom() {
        val app = RuntimeEnvironment.getApplication()
        val settings = Settings(app)
        settings.pingAddress = PingAddressPresets.DEFAULT_URL
        var formState by mutableStateOf(SettingsFormState.from(settings))
        compose.setContent {
            YaxcTheme(YaxcThemeStyle.LightSlate) {
                SettingsScreen(
                    formState = formState,
                    generatedXHwid = "generated-hwid",
                    tunRoutes = emptyList(),
                    onFormStateChange = { formState = it },
                    onTunRoutesSave = {},
                    onBack = {},
                    onSave = {},
                    onSystemVpnSettings = {},
                    onOpenCoreDns = {},
                )
            }
        }

        val row = compose.onNodeWithTag("settings:ping-preset")
        row.performScrollTo().performClick()
        compose.onNodeWithTag("settings:ping-preset:google-connectivity").assertIsSelected()
        compose.onNodeWithTag("settings:ping-preset-list")
            .performScrollToNode(hasTestTag("settings:ping-preset:apple"))
        compose.onNodeWithTag("settings:ping-preset:apple").performClick()
        val appleUrl = "https://captive.apple.com/hotspot-detect.html"
        assertEquals(appleUrl, formState.pingAddress)
        assertEquals(PingAddressPresets.DEFAULT_URL, settings.pingAddress)
        compose.onNode(hasTestTag("settings:ping-preset") and hasText("Apple")).assertIsDisplayed()

        val manualUrl = "https://example.org/probe"
        compose.onNode(hasSetTextAction() and hasText(appleUrl)).performScrollTo().performTextReplacement(manualUrl)
        assertEquals(manualUrl, formState.pingAddress)
        compose.onNode(hasTestTag("settings:ping-preset") and hasText(app.getString(R.string.settingsDnsPresetCustom)))
            .performScrollTo().assertIsDisplayed()
    }
}
