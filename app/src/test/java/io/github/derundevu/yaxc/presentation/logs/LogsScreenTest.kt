package io.github.derundevu.yaxc.presentation.logs

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.YaxcThemeStyle
import io.github.derundevu.yaxc.testing.RegressionApplication
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = RegressionApplication::class, sdk = [34], qualifiers = "w1280dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LogsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun wideWindowPlacesSearchBesideFiltersAndKeepsLogListFullWidth() {
        compose.setContent {
            YaxcTheme(YaxcThemeStyle.LightSlate) {
                LogsScreen(
                    state = sampleState(),
                    onBack = {},
                    onQueryChange = {},
                    onToggleLevel = {},
                    onSelectAllLevels = {},
                    onToggleSource = {},
                    onSelectAllSources = {},
                    onTogglePause = {},
                    onClear = {},
                    onCopyEntry = {},
                    onCopyVisible = {},
                    onExportVisible = {},
                )
            }
        }

        val viewport = compose.onRoot().getUnclippedBoundsInRoot()
        val searchBounds = compose.onNodeWithTag("logs_search").assertIsDisplayed().getUnclippedBoundsInRoot()
        val levelBounds = compose.onNodeWithTag("logs_level_filter").assertIsDisplayed().getUnclippedBoundsInRoot()
        val pauseBounds = compose.onNodeWithTag("logs_pause").assertIsDisplayed().getUnclippedBoundsInRoot()
        val statusBounds = compose.onNodeWithTag("logs_status").assertIsDisplayed().getUnclippedBoundsInRoot()
        val countsBounds = compose.onNodeWithTag("logs_counts").assertIsDisplayed().getUnclippedBoundsInRoot()
        val listBounds = compose.onNodeWithTag("logs_list").assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("Expected search beside level filter on wide screen", searchBounds.right < levelBounds.left)
        assertTrue("Expected pause beside filters", pauseBounds.top < searchBounds.bottom)
        assertTrue("Expected status and counts on one row", countsBounds.left > statusBounds.right && countsBounds.top < statusBounds.bottom + 8.dp)
        assertTrue("Expected log list to use full wide width", (listBounds.right - listBounds.left) > (viewport.right - viewport.left) - 64.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h760dp-mdpi")
    fun compactPortraitStacksSearchAboveFilters() {
        compose.setContent {
            YaxcTheme(YaxcThemeStyle.MidnightBlue) {
                LogsScreen(
                    state = sampleState(),
                    onBack = {},
                    onQueryChange = {},
                    onToggleLevel = {},
                    onSelectAllLevels = {},
                    onToggleSource = {},
                    onSelectAllSources = {},
                    onTogglePause = {},
                    onClear = {},
                    onCopyEntry = {},
                    onCopyVisible = {},
                    onExportVisible = {},
                )
            }
        }

        val searchBounds = compose.onNodeWithTag("logs_search").assertIsDisplayed().getUnclippedBoundsInRoot()
        val levelBounds = compose.onNodeWithTag("logs_level_filter").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Expected filters below search on narrow screen", levelBounds.top >= searchBounds.bottom)
        compose.onNodeWithTag("logs_list").assertIsDisplayed()
    }

    private fun sampleState() = LogsUiState(
        entries = listOf(
            LogEntry(
                id = 1L,
                timestamp = "12:00:00",
                level = LogLevel.Info,
                source = LogSource.Xray,
                tag = "proxy",
                message = "accepted tcp:example.invalid:443 -> proxy",
            ),
        ),
        selectedLevels = setOf(LogLevel.Info),
        selectedSources = setOf(LogSource.Xray),
        totalCount = 1,
        status = LogStreamStatus.Live,
    )
}
