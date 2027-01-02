package io.github.derundevu.yaxc.presentation.main

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.database.Link
import io.github.derundevu.yaxc.dto.ProfileList
import io.github.derundevu.yaxc.dto.SubscriptionMetadata
import io.github.derundevu.yaxc.helper.SubscriptionRefreshHelper
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.YaxcThemeStyle
import io.github.derundevu.yaxc.testing.RegressionApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = RegressionApplication::class, sdk = [34], qualifiers = "w420dp-h900dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainSubscriptionCardTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun quotaUsesBothDirectionsClampsOverageAndClearsPreviousSourceAnnouncement() {
        val metadata = mutableStateOf(SubscriptionMetadata(
            uploadBytes = 1_073_741_824L,
            downloadBytes = 4_294_967_296L,
            totalBytes = 21_474_836_480L,
            announce = "Provider maintenance tonight",
        ))
        compose.setContent {
            YaxcTheme { MainScreenTestContent(MainUiState(selectedSourceMetadata = metadata.value), {}) }
        }
        assertEquals(0.25f, progress(), 0.0001f)
        compose.onNodeWithTag("main:subscription-announce", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle {
            metadata.value = SubscriptionMetadata(downloadBytes = 30_064_771_072L, totalBytes = 21_474_836_480L)
        }
        assertEquals(1f, progress(), 0f)
        compose.onNodeWithTag("main:subscription-announce", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun unknownAndUnlimitedQuotasNeverShowAFictitiousProgressBar() {
        val metadata = mutableStateOf(SubscriptionMetadata(downloadBytes = 5_368_709_120L, totalBytes = 0L))
        compose.setContent {
            YaxcTheme { MainScreenTestContent(MainUiState(selectedSourceMetadata = metadata.value), {}) }
        }
        compose.onNodeWithTag("main:subscription-traffic", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("main:subscription-traffic-progress", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { metadata.value = SubscriptionMetadata(downloadBytes = 5_368_709_120L) }
        compose.onNodeWithTag("main:subscription-traffic-progress", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { metadata.value = SubscriptionMetadata(totalBytes = 21_474_836_480L) }
        compose.onNodeWithTag("main:subscription-traffic-progress", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { metadata.value = SubscriptionMetadata() }
        compose.onNodeWithTag("main:subscription-traffic", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun resizingMovesTheFollowingCardContinuouslyAndCanReverseBeforeSettling() {
        val subscription = SubscriptionMetadata(
            downloadBytes = 5_368_709_120L,
            totalBytes = 21_474_836_480L,
            announce = "Provider maintenance tonight. Your subscription remains available after maintenance.",
        )
        val metadata = mutableStateOf<SubscriptionMetadata?>(subscription)
        compose.setContent {
            YaxcTheme {
                MainScreenTestContent(
                    MainUiState(
                        tabs = listOf(Link(id = 1, name = "Subscription group")),
                        selectedSourceMetadata = metadata.value,
                        liveRoutingAvailable = true,
                    ), {},
                )
            }
        }
        val expanded = cardHeight()
        val expandedFollowingTop = followingTop()
        val expandedSourceTop = sourceTop()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { metadata.value = null }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(64)
        val shrinking = cardHeight()
        assertTrue("Height must interpolate instead of snapping", shrinking < expanded)
        assertEquals(expanded - shrinking, expandedFollowingTop - followingTop(), 2f)
        assertEquals(expanded - shrinking, expandedSourceTop - sourceTop(), 2f)
        compose.mainClock.advanceTimeBy(1_500)
        val collapsed = cardHeight()
        assertTrue("Shrink must have an intermediate height", shrinking > collapsed)

        compose.runOnIdle { metadata.value = subscription }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(64)
        val growing = cardHeight()
        assertTrue("Grow must have an intermediate height", growing > collapsed && growing < expanded)
        compose.runOnIdle { metadata.value = null }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_500)
        assertEquals(collapsed, cardHeight(), 1f)
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun blockingTrafficKeepsTheCardAndFollowingContentInPlaceAndOffersRetry() {
        val blocked = mutableStateOf(false)
        val actions = mutableListOf<MainAction>()
        compose.setContent {
            YaxcTheme(style = YaxcThemeStyle.Graphite) {
                MainScreenTestContent(
                    MainUiState(
                        isRunning = true,
                        isBlocked = blocked.value,
                        selectedSourceName = "Subscription group",
                        selectedProfileName = "Active route",
                        tabs = listOf(Link(id = 1, name = "Subscription group")),
                        liveRoutingAvailable = true,
                    ),
                    actions::add,
                )
            }
        }
        val warning = compose.onNodeWithTag("main:kill-switch-blocked", useUnmergedTree = true)
        warning.assertDoesNotExist()
        val height = cardHeight()
        val nextTop = followingTop()

        compose.runOnIdle { blocked.value = true }
        warning.assertIsDisplayed()
        assertEquals(height, cardHeight(), 0f)
        assertEquals(nextTop, followingTop(), 0f)
        compose.onNodeWithTag("main:connect:profile-pill").performClick()
        assertEquals(listOf(MainAction.ReconnectVpnClicked), actions)

        compose.runOnIdle { blocked.value = false }
        warning.assertDoesNotExist()
        assertEquals(nextTop, followingTop(), 0f)
    }

    @Test
    fun subscriptionSummaryDisplaysResolvedAutoUpdateIntervalWithAutoUpdateLabel() {
        val app = RuntimeEnvironment.getApplication()
        val resolvedMinutes = mutableStateOf<Int?>(
            SubscriptionRefreshHelper.resolveRefreshIntervalMinutes(
                manualIntervalMinutes = 15,
                providerIntervalMinutes = 60,
                globalIntervalMinutes = 180,
            ),
        )
        compose.setContent {
            YaxcTheme {
                MainScreenTestContent(
                    MainUiState(
                        selectedSourceName = "Subscription",
                        selectedSourceAutoUpdateMinutes = resolvedMinutes.value,
                    ),
                    {},
                )
            }
        }
        compose.onNodeWithText(
            app.getString(R.string.mainSubscriptionAutoUpdateShort, 15),
            substring = true,
            useUnmergedTree = true,
        ).assertIsDisplayed()

        compose.runOnIdle {
            resolvedMinutes.value = SubscriptionRefreshHelper.resolveRefreshIntervalMinutes(
                manualIntervalMinutes = null,
                providerIntervalMinutes = 60,
                globalIntervalMinutes = 180,
            )
        }
        compose.onNodeWithText(
            app.getString(R.string.mainSubscriptionAutoUpdateHoursShort, 1),
            substring = true,
            useUnmergedTree = true,
        ).assertIsDisplayed()

        compose.runOnIdle {
            resolvedMinutes.value = SubscriptionRefreshHelper.resolveRefreshIntervalMinutes(
                manualIntervalMinutes = null,
                providerIntervalMinutes = null,
                globalIntervalMinutes = 180,
            )
        }
        compose.onNodeWithText(
            app.getString(R.string.mainSubscriptionAutoUpdateHoursShort, 3),
            substring = true,
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun selectingDifferentProfilesKeepsRowHeightsAndAdjacentPositionsUnchanged() {
        val selectedId = mutableStateOf(1L)
        val source = Link(id = 10L, name = "Profiles")
        val items = listOf(
            MainProfileItem(ProfileList(id = 1L, index = 0, name = "Сервер 1 Alpha", link = 10L), "vless"),
            MainProfileItem(ProfileList(id = 2L, index = 1, name = "Сервер 2 Beta", link = 10L), "vless"),
            MainProfileItem(ProfileList(id = 3L, index = 2, name = "Сервер 3 Gamma", link = 10L), "vless"),
        )
        compose.setContent {
            YaxcTheme {
                MainScreenTestContent(
                    MainUiState(
                        tabs = listOf(source),
                        selectedTabId = 10L,
                        selectedSourceId = 10L,
                        selectedSourceName = "Profiles",
                        selectedProfileId = selectedId.value,
                        selectedProfileName = items.first { it.profile.id == selectedId.value }.profile.name,
                        filteredProfiles = items,
                    ),
                    {},
                )
            }
        }
        fun rowBounds(id: Long) = compose.onNodeWithTag("profile:$id", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot

        val initial1 = rowBounds(1L)
        val initial2 = rowBounds(2L)
        val initial3 = rowBounds(3L)

        compose.runOnIdle { selectedId.value = 2L }
        compose.waitForIdle()
        assertEquals(initial1, rowBounds(1L))
        assertEquals(initial2, rowBounds(2L))
        assertEquals(initial3, rowBounds(3L))

        compose.runOnIdle { selectedId.value = 3L }
        compose.waitForIdle()
        assertEquals(initial1, rowBounds(1L))
        assertEquals(initial2, rowBounds(2L))
        assertEquals(initial3, rowBounds(3L))
    }

    private fun cardHeight(): Float = compose.onNodeWithTag("main:connection-analytics")
        .fetchSemanticsNode().boundsInRoot.height

    private fun followingTop(): Float = compose.onNodeWithTag("main:live-routing")
        .fetchSemanticsNode().boundsInRoot.top

    private fun sourceTop(): Float = compose.onNodeWithTag("source:1")
        .fetchSemanticsNode().boundsInRoot.top

    private fun progress(): Float = compose.onNodeWithTag("main:subscription-traffic-progress", useUnmergedTree = true)
        .fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
}
