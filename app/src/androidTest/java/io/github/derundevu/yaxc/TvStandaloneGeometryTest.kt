package io.github.derundevu.yaxc

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.derundevu.yaxc.activity.LinksManagerActivity
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcGlassPanel
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcIconButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcScaffold
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TvStandaloneGeometryTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun scaffoldCentersBarsAndBodyOnlyOnTv() {
        val tv = mutableStateOf(false)
        val screenWidthDp = mutableStateOf(1280f)
        compose.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply {
                val device = if (tv.value) Configuration.UI_MODE_TYPE_TELEVISION else Configuration.UI_MODE_TYPE_NORMAL
                uiMode = (uiMode and Configuration.UI_MODE_TYPE_MASK.inv()) or device
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                // The same wide layout can be tested on a phone emulator or a TV.
                val density = Density(constraints.maxWidth / screenWidthDp.value)
                CompositionLocalProvider(LocalConfiguration provides configuration, LocalDensity provides density) {
                    YaxcTheme {
                        Box(Modifier.fillMaxSize().testTag("window").consumeWindowInsets(WindowInsets.safeDrawing)) {
                            YaxcScaffold(
                                topBar = { Box(Modifier.fillMaxWidth().height(40.dp).testTag("top")) },
                                bottomBar = { Box(Modifier.fillMaxWidth().height(40.dp).testTag("bottom")) },
                            ) {
                                Box(Modifier.fillMaxSize().testTag("body"))
                            }
                        }
                    }
                }
            }
        }
        fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val window = bounds("window")
        for (tag in listOf("top", "body", "bottom")) {
            assertEquals(window.width, bounds(tag).width, 1f)
        }
        assertEquals(window.top, bounds("top").top, 1f)
        assertEquals(window.bottom, bounds("bottom").bottom, 1f)

        fun assertTvFrame(expectedWidthDp: Float, screenWidthDp: Float) {
            val expectedWidth = window.width * expectedWidthDp / screenWidthDp
            val expectedVerticalMargin = window.width * 28f / screenWidthDp
            for (tag in listOf("top", "body", "bottom")) {
                val bounds = bounds(tag)
                assertEquals(expectedWidth, bounds.width, 1f)
                assertEquals(window.center.x, bounds.center.x, 1f)
            }
            assertEquals(window.top + expectedVerticalMargin, bounds("top").top, 1f)
            assertEquals(window.bottom - expectedVerticalMargin, bounds("bottom").bottom, 1f)
            assertEquals(bounds("top").bottom, bounds("body").top, 1f)
            assertEquals(bounds("bottom").top, bounds("body").bottom, 1f)
        }

        compose.runOnIdle { tv.value = true }
        assertTvFrame(expectedWidthDp = 800f, screenWidthDp = 1280f)
        compose.runOnIdle { screenWidthDp.value = 800f }
        assertTvFrame(expectedWidthDp = 704f, screenWidthDp = 800f)
    }

    @Test
    fun materialFocusOutlineFollowsVisualTargetInsteadOfTouchPadding() {
        val requester = FocusRequester()
        compose.setContent {
            val tv = Configuration(LocalConfiguration.current).apply {
                uiMode = (uiMode and Configuration.UI_MODE_TYPE_MASK.inv()) or Configuration.UI_MODE_TYPE_TELEVISION
            }
            CompositionLocalProvider(LocalConfiguration provides tv, LocalMinimumInteractiveComponentSize provides 80.dp) {
                MaterialTheme(colorScheme = lightColorScheme(primary = Color.Red)) {
                    Box(Modifier.background(Color.Black).testTag("focus-cell")) {
                        YaxcIconButton(
                            onClick = {},
                            modifier = Modifier.focusRequester(requester).testTag("focus-button"),
                        ) {}
                    }
                }
            }
        }

        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        compose.runOnIdle { assertTrue(requester.requestFocus()) }
        val cell = compose.onNodeWithTag("focus-cell")
        val cellBounds = cell.fetchSemanticsNode().boundsInRoot
        val buttonBounds = compose.onNodeWithTag("focus-button").fetchSemanticsNode().boundsInRoot
        assertTrue(buttonBounds.top > cellBounds.top)
        assertTrue(buttonBounds.bottom < cellBounds.bottom)
        val pixels = cell.captureToImage().toPixelMap()
        val innerTop = (buttonBounds.top - cellBounds.top).toInt()
        assertEquals(Color.Black.toArgb(), pixels[pixels.width / 2, 1].toArgb())
        assertEquals(Color.Red.toArgb(), pixels[pixels.width / 2, innerTop + 1].toArgb())
    }

    @Test
    fun clickableGlassPanelFocusOutlineCoversItsMinimumHeight() {
        val requester = FocusRequester()
        compose.setContent {
            val tv = Configuration(LocalConfiguration.current).apply {
                uiMode = (uiMode and Configuration.UI_MODE_TYPE_MASK.inv()) or Configuration.UI_MODE_TYPE_TELEVISION
            }
            CompositionLocalProvider(LocalConfiguration provides tv) {
                YaxcTheme {
                    MaterialTheme(colorScheme = lightColorScheme(primary = Color.Red)) {
                        YaxcGlassPanel(
                            modifier = Modifier.heightIn(min = 56.dp)
                                .focusRequester(requester).testTag("glass-panel"),
                            contentPadding = PaddingValues(0.dp),
                            borderColor = Color.Blue,
                            shadowElevation = 0.dp,
                            onClick = {},
                        ) {
                            Box(Modifier.height(24.dp))
                        }
                    }
                }
            }
        }

        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        compose.runOnIdle { assertTrue(requester.requestFocus()) }
        val pixels = compose.onNodeWithTag("glass-panel").captureToImage().toPixelMap()
        val inset = with(compose.density) { 2.dp.roundToPx() }
        val center = pixels.width / 2
        assertEquals(Color.Red.toArgb(), pixels[center, inset].toArgb())
        assertEquals(Color.Red.toArgb(), pixels[center, pixels.height - 1 - inset].toArgb())
    }

    @Test
    fun tvSourceFormKeepsActionsVisibleWhileFieldsScroll() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue((context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) ==
            Configuration.UI_MODE_TYPE_TELEVISION)
        ActivityScenario.launch<LinksManagerActivity>(LinksManagerActivity.openLink(context)).use {
            val close = compose.onNodeWithText(context.getString(R.string.close))
            val create = compose.onNodeWithText(context.getString(R.string.createSource))
            close.assertIsDisplayed()
            create.assertIsDisplayed()
            val initialFooter = create.fetchSemanticsNode().boundsInRoot
            compose.onNodeWithText(context.getString(R.string.linkCustomHeaders), useUnmergedTree = true)
                .performScrollTo().assertIsDisplayed()
            assertEquals(initialFooter, create.fetchSemanticsNode().boundsInRoot)
            close.assertIsDisplayed().performClick()
        }
    }
}
