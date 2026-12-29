package io.github.derundevu.yaxc.presentation.main

import android.content.res.Configuration
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.database.Link
import io.github.derundevu.yaxc.dto.ProfileList
import io.github.derundevu.yaxc.dto.SubscriptionMetadata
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
@Config(application = RegressionApplication::class, sdk = [34], qualifiers = "w1024dp-h700dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AdaptiveMainUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun tvTwoPaneUsesSharedConnectionCardActionBubblesAndFloatingConnectButton() {
        val app = RuntimeEnvironment.getApplication()
        val actions = mutableListOf<MainAction>()
        val source = Link(id = 10L, name = "Shared Sub")
        val profile = MainProfileItem(
            profile = ProfileList(id = 20L, index = 0, name = "Node Alpha", link = 10L),
            summary = "vless",
            pingState = MainPingState.Idle,
        )
        val state = MainUiState(
            tabs = listOf(source),
            selectedTabId = 10L,
            selectedSourceId = 10L,
            selectedSourceName = "Shared Sub",
            selectedSourceMetadata = SubscriptionMetadata(
                downloadBytes = 2_147_483_648L,
                totalBytes = 10_737_418_240L,
                announce = "TV banner",
            ),
            selectedProfileId = 20L,
            selectedProfileName = "Node Alpha",
            filteredProfiles = listOf(profile),
        )

        compose.setContent {
            val tvConfig = Configuration(LocalConfiguration.current).apply {
                uiMode = (uiMode and Configuration.UI_MODE_TYPE_MASK.inv()) or Configuration.UI_MODE_TYPE_TELEVISION
            }
            CompositionLocalProvider(LocalConfiguration provides tvConfig) {
                YaxcTheme(style = YaxcThemeStyle.Mint) {
                    MainScreenTestContent(state = state, onAction = actions::add)
                }
            }
        }

        compose.onNodeWithTag("main:connection-analytics").assertIsDisplayed()
        compose.onNodeWithTag("main:connection-ping").assertIsDisplayed().performClick()
        assertTrue(MainAction.PingClicked in actions)
        compose.onNodeWithText(app.getString(R.string.mainConnectionInfo)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.refreshLinks)).assertIsDisplayed()

        compose.onNodeWithTag("main:subscription-traffic", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("main:subscription-announce", useUnmergedTree = true).assertIsDisplayed()

        compose.onNodeWithTag("main:adaptive:connect").assertIsDisplayed().performClick()
        assertTrue(MainAction.ToggleVpnClicked in actions)

        compose.onNodeWithTag("source:10:menu").assertIsDisplayed().performClick()
        compose.onNodeWithText(app.getString(R.string.mainBatchPingAction)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.connectionDismiss)).performClick()
        val profileMenu = compose.onNodeWithTag("profile:20:menu").assertIsDisplayed()
        val connect = compose.onNodeWithTag("main:adaptive:connect")
        assertTrue(profileMenu.getUnclippedBoundsInRoot().right < connect.getUnclippedBoundsInRoot().left)

        compose.onNodeWithTag("main:adaptive:add").assertIsDisplayed().performClick()
        compose.onNodeWithText(app.getString(R.string.deviceTransferTitle)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.connectionDismiss)).performClick()

        compose.onNodeWithTag("main:rail:routing").performClick()
        compose.onNodeWithTag("live-routing:content").assertIsDisplayed()
        compose.onNodeWithTag("main:rail:settings").performClick()
        compose.onNodeWithTag("main:tv:settings:about").assertIsDisplayed().performClick()
        compose.onNodeWithTag("settings:versions").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w853dp-h480dp-television-mdpi")
    fun tvStartFocusDoesNotScrollTheConnectionStatusOutOfView() {
        compose.setContent {
            YaxcTheme(style = YaxcThemeStyle.Mint) {
                MainScreenTestContent(state = MainUiState(), onAction = {})
            }
        }

        val status = compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.mainStatusStopped))
            .assertIsDisplayed()
        val clippedHeight = status.fetchSemanticsNode().boundsInRoot.height
        val fullBounds = status.getUnclippedBoundsInRoot()
        val fullHeight = with(compose.density) { (fullBounds.bottom - fullBounds.top).toPx() }
        assertEquals(fullHeight, clippedHeight, 1f)
    }

    @Test
    fun tabletKeepsConnectionControlsVisibleWhileProfilesScrollAndReflow() {
        val width = mutableStateOf(1024.dp)
        val height = mutableStateOf(700.dp)
        val source = Link(id = 1L, name = "Tablet Sub")
        val profiles = List(60) { index ->
            MainProfileItem(
                profile = ProfileList(id = index + 10L, index = index, name = "Tablet Node $index", link = source.id),
                summary = "vless",
                pingState = MainPingState.Idle,
            )
        }
        val state = MainUiState(
            tabs = listOf(source),
            selectedTabId = source.id,
            selectedSourceId = source.id,
            selectedSourceName = source.name,
            selectedProfileId = profiles[20].profile.id,
            selectedProfileName = profiles[20].profile.name,
            filteredProfiles = profiles,
        )

        compose.setContent {
            YaxcTheme(style = YaxcThemeStyle.Mint) {
                Box(Modifier.size(width.value, height.value)) {
                    MainScreenTestContent(state = state, onAction = {})
                }
            }
        }

        val status = compose.onNodeWithTag("main:adaptive:status")
        val power = compose.onNodeWithContentDescription(RuntimeEnvironment.getApplication().getString(R.string.vpnStart))
        val card = compose.onNodeWithTag("main:connection-analytics")
        val profile = compose.onNodeWithTag("main:connection-profile", useUnmergedTree = true)
        val pill = compose.onNodeWithTag("main:connect:profile-pill")
        val list = compose.onNodeWithTag("main:profiles")
        val selected = compose.onNodeWithTag("profile:${state.selectedProfileId}")
        val wideStatus = status.assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(list.getUnclippedBoundsInRoot().right < wideStatus.left)
        val widePower = power.assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(list.getUnclippedBoundsInRoot().right < widePower.left)
        val wideCard = card.assertIsDisplayed().getUnclippedBoundsInRoot()
        val wideProfile = profile.assertIsDisplayed().assertTextEquals(state.selectedProfileName)
            .getUnclippedBoundsInRoot()
        assertTrue(wideCard.bottom < widePower.top)
        assertTrue(wideProfile.top > wideCard.top && wideProfile.bottom < wideCard.bottom)
        assertTrue(wideProfile.left >= wideCard.left && wideProfile.right <= wideCard.right)
        assertEquals((wideCard.left + wideCard.right).value, (widePower.left + widePower.right).value, 2f)
        pill.assertDoesNotExist()
        list.performScrollToIndex(21)
        selected.assertIsDisplayed()
        assertEquals(wideStatus, status.assertIsDisplayed().getUnclippedBoundsInRoot())
        assertEquals(widePower, power.assertIsDisplayed().getUnclippedBoundsInRoot())

        compose.runOnIdle { width.value = 700.dp; height.value = 520.dp }
        assertTrue(status.assertIsDisplayed().getUnclippedBoundsInRoot().bottom < list.getUnclippedBoundsInRoot().top)
        assertTrue(card.assertIsDisplayed().getUnclippedBoundsInRoot().bottom < list.getUnclippedBoundsInRoot().top)
        assertTrue(power.assertIsDisplayed().getUnclippedBoundsInRoot().bottom < list.getUnclippedBoundsInRoot().top)
        pill.assertDoesNotExist()
        selected.assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-mdpi")
    fun tabletPortraitUsesPhoneComposition() {
        compose.setContent {
            YaxcTheme(style = YaxcThemeStyle.Mint) {
                Box(Modifier.size(800.dp, 1280.dp)) {
                    MainScreenTestContent(state = MainUiState(), onAction = {})
                }
            }
        }

        compose.onNodeWithTag("main:connect:profile-pill").assertExists()
        compose.onNodeWithTag("main:rail:connect").assertDoesNotExist()
    }

    @Test
    fun portraitSettingsBackReturnsToCategoriesBeforeConnect() {
        val width = mutableStateOf(1024.dp)
        val height = mutableStateOf(700.dp)
        lateinit var back: () -> Unit
        val app = RuntimeEnvironment.getApplication()
        compose.setContent {
            back = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher::onBackPressed
            YaxcTheme(style = YaxcThemeStyle.Mint) {
                Box(Modifier.size(width.value, height.value)) {
                    MainScreenTestContent(state = MainUiState(), onAction = {})
                }
            }
        }

        compose.onNodeWithTag("main:rail:settings").performClick()
        compose.onNodeWithText(app.getString(R.string.settingsTabBasic)).assertIsDisplayed()
        compose.onNodeWithContentDescription(app.getString(R.string.navigateBack)).assertDoesNotExist()
        compose.runOnIdle { width.value = 700.dp; height.value = 520.dp }
        compose.onNodeWithText(app.getString(R.string.settingsTabBasic)).assertIsDisplayed()
        compose.onNodeWithContentDescription(app.getString(R.string.navigateBack)).assertIsDisplayed()

        compose.runOnIdle { back() }
        compose.onNodeWithText(app.getString(R.string.settingsTabBasic)).assertDoesNotExist()
        compose.onNodeWithContentDescription(app.getString(R.string.navigateBack)).assertDoesNotExist()
        compose.onNodeWithTag("main:tablet:settings:preferences").assertIsDisplayed()
        compose.runOnIdle { back() }
        compose.onNodeWithTag("main:profiles").assertIsDisplayed()
    }

    @Test
    fun wideTabletSettingsOmitsSettingsHeadingAndCentersCategories() {
        val app = RuntimeEnvironment.getApplication()
        compose.setContent {
            YaxcTheme(style = YaxcThemeStyle.Mint) {
                Box(Modifier.size(1280.dp, 800.dp)) {
                    MainScreenTestContent(state = MainUiState(), onAction = {})
                }
            }
        }

        compose.onNodeWithTag("main:rail:settings").performClick()
        // Only the rail tab has the "Settings" label; no standalone page heading in TabletSettings.
        compose.onNodeWithTag("main:rail:settings").assertIsDisplayed()
        assertEquals(1, compose.onAllNodes(androidx.compose.ui.test.hasText(app.getString(R.string.settings))).fetchSemanticsNodes().size)
        compose.onNodeWithContentDescription(app.getString(R.string.navigateBack)).assertDoesNotExist()

        val rootBounds = compose.onNodeWithTag("main:tablet:settings").getUnclippedBoundsInRoot()
        val firstCategory = compose.onNodeWithTag("main:tablet:settings:device-transfer").assertIsDisplayed().getUnclippedBoundsInRoot()
        val lastCategory = compose.onNodeWithTag("main:tablet:settings:about").assertIsDisplayed().getUnclippedBoundsInRoot()
        val preferencesHeading = compose.onAllNodes(androidx.compose.ui.test.hasText(app.getString(R.string.preferences)))[1]
            .getUnclippedBoundsInRoot()

        assertTrue(firstCategory.top > preferencesHeading.bottom)
        val categoriesCenter = (firstCategory.top.value + lastCategory.bottom.value) / 2f
        val rootCenter = (rootBounds.top.value + rootBounds.bottom.value) / 2f
        assertEquals(rootCenter, categoriesCenter, 24f)
    }

    @Test
    fun tabletSettingsRendersAllDestinationsInlineWithoutLeavingMain() {
        val app = RuntimeEnvironment.getApplication()
        val actions = mutableListOf<MainAction>()
        compose.setContent {
            YaxcTheme(style = YaxcThemeStyle.Mint) {
                Box(Modifier.size(1280.dp, 800.dp)) {
                    MainScreenTestContent(state = MainUiState(), onAction = actions::add)
                }
            }
        }

        compose.onNodeWithTag("main:rail:settings").performClick()

        compose.onNodeWithTag("main:tablet:settings:device-transfer").assertIsDisplayed().performClick()
        compose.onNodeWithText(app.getString(R.string.deviceTransferReceive)).assertIsDisplayed()

        compose.onNodeWithTag("main:tablet:settings:assets").assertIsDisplayed().performClick()
        compose.onNodeWithText(app.getString(R.string.assetsScreenLead)).assertIsDisplayed()

        compose.onNodeWithTag("main:tablet:settings:links").assertIsDisplayed().performClick()
        compose.onNodeWithTag("links:list").assertIsDisplayed()

        compose.onNodeWithTag("main:tablet:settings:logs").assertIsDisplayed().performClick()
        compose.onNodeWithTag("logs_clear").assertIsDisplayed()

        compose.onNodeWithTag("main:tablet:settings:about").assertIsDisplayed().performClick()
        compose.onNodeWithTag("settings:versions").assertIsDisplayed()

        assertTrue("Expected inline editors instead of launching external activities, got $actions", actions.isEmpty())
    }
}
