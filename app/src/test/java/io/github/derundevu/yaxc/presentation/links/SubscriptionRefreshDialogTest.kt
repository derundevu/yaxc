package io.github.derundevu.yaxc.presentation.links

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import io.github.derundevu.yaxc.helper.SubscriptionRefreshHelper
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcMessageDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTopActionToast
import io.github.derundevu.yaxc.testing.RegressionApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = RegressionApplication::class, sdk = [34], qualifiers = "en-rUS-w420dp-h900dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SubscriptionRefreshDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun unchangedPartialImportListsSkippedNamesAndProtocolsInsteadOfClaimingNothingNew() {
        val open = mutableStateOf(true)
        val result = SubscriptionRefreshHelper.RefreshResult(1, 1, 0, warnings = listOf(
            SubscriptionRefreshHelper.SourceWarning(7, "Synthetic source", listOf(
                SubscriptionRefreshHelper.SkippedProfile("Unsupported node", "anytls"),
            )),
        ))
        compose.setContent {
            YaxcTheme {
                if (open.value) SubscriptionRefreshDialog(result, onClose = { open.value = false })
            }
        }
        compose.onNodeWithText("Nothing new").assertDoesNotExist()
        compose.onNodeWithText("Supported profiles were processed, but some entries were skipped.").assertIsDisplayed()
        compose.onNodeWithText("Synthetic source").assertIsDisplayed()
        compose.onNodeWithText("Unsupported node · anytls").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithText("Unsupported node · anytls").assertDoesNotExist()
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    @Config(qualifiers = "en-rUS-w1024dp-h576dp-television-mdpi")
    fun tvReportStartsOnCloseScrollsWithTheRemoteAndReturnsFocusToTheOpener() {
        val open = mutableStateOf(false)
        val entries = List(40) { index -> "Added profile ${index + 1}" }
        val result = SubscriptionRefreshHelper.RefreshResult(
            attempted = 1,
            refreshed = 1,
            failed = 0,
            changes = listOf(
                SubscriptionRefreshHelper.SourceChanges(7, "Synthetic source", entries, emptyList(), emptyList()),
            ),
        )
        compose.setContent {
            YaxcTheme {
                Button(
                    onClick = { open.value = true },
                    modifier = Modifier.focusProperties { canFocus = true },
                ) { Text("Refresh subscriptions") }
                if (open.value) SubscriptionRefreshDialog(result, onClose = { open.value = false })
            }
        }

        val opener = compose.onNodeWithText("Refresh subscriptions")
        opener.performSemanticsAction(SemanticsActions.RequestFocus)
        opener.assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        val close = compose.onNodeWithText("Close").assertIsFocused()
        compose.onNodeWithText(entries.first()).assertIsDisplayed()
        val lastEntry = compose.onNodeWithText(entries.last()).assertIsNotDisplayed()

        close.performKeyInput { pressKey(Key.DirectionUp) }
        val report = compose.onNode(hasScrollAction() and isFocused()).assertIsFocused()
        var remainingSteps = entries.size
        while (!lastEntry.isDisplayed() && remainingSteps-- > 0) {
            report.performKeyInput { pressKey(Key.DirectionDown) }
        }
        lastEntry.assertIsDisplayed()
        report.performKeyInput { pressKey(Key.DirectionRight) }
        close.assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        close.assertDoesNotExist()
        opener.assertIsFocused()
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    @Config(qualifiers = "en-rUS-w1024dp-h576dp-television-mdpi")
    fun tvDestructiveMessageStartsOnCancelAndSelectDoesNotConfirm() {
        val open = mutableStateOf(true)
        var confirmed = false
        compose.setContent {
            YaxcTheme {
                if (open.value) {
                    YaxcMessageDialog(
                        title = "Delete source",
                        message = "Delete the source and its profiles?",
                        confirmLabel = "Delete",
                        onConfirm = { confirmed = true },
                        onDismiss = { open.value = false },
                        dismissLabel = "Cancel",
                    )
                }
            }
        }

        compose.onNodeWithText("Cancel").assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.onNodeWithText("Delete source").assertDoesNotExist()
        assertFalse(confirmed)
    }

    @Test
    fun topActionToastAutoDismissesAndOpensDetailsOnAction() {
        val visible = mutableStateOf(true)
        var actions = 0
        var dismissals = 0
        compose.setContent {
            YaxcTheme {
                YaxcTopActionToast(
                    visible = visible.value,
                    message = "Subscription update errors",
                    actionLabel = "Open",
                    onAction = {
                        actions += 1
                        visible.value = false
                    },
                    onDismiss = {
                        dismissals += 1
                        visible.value = false
                    },
                    autoDismissMillis = 1_000L,
                    toastTag = "toast",
                    actionTag = "toast:action",
                )
            }
        }

        compose.onNodeWithTag("toast").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1_500L)
        compose.waitForIdle()
        assertEquals(1, dismissals)
        compose.onNodeWithTag("toast").assertDoesNotExist()

        compose.runOnIdle { visible.value = true }
        compose.onNodeWithTag("toast:action").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, actions)
        assertEquals(1, dismissals)
        compose.onNodeWithTag("toast").assertDoesNotExist()
    }

    @Test
    fun topActionToastDismissesOnSwipeUpAndSwipeSideways() {
        val visible = mutableStateOf(true)
        var dismissals = 0
        compose.setContent {
            YaxcTheme {
                YaxcTopActionToast(
                    visible = visible.value,
                    message = "Subscription update errors",
                    actionLabel = "Open",
                    onAction = {},
                    onDismiss = {
                        dismissals += 1
                        visible.value = false
                    },
                    autoDismissMillis = 0L,
                    toastTag = "toast",
                    actionTag = "toast:action",
                )
            }
        }

        compose.onNodeWithTag("toast").assertIsDisplayed().performTouchInput {
            swipeUp(startY = centerY, endY = centerY - height * 0.8f, durationMillis = 120L)
        }
        compose.waitForIdle()
        assertEquals(1, dismissals)
        compose.onNodeWithTag("toast").assertDoesNotExist()

        compose.runOnIdle { visible.value = true }
        compose.onNodeWithTag("toast").assertIsDisplayed().performTouchInput {
            swipeRight(startX = left + width * 0.1f, endX = right + width * 0.6f, durationMillis = 120L)
        }
        compose.waitForIdle()
        assertEquals(2, dismissals)
        compose.onNodeWithTag("toast").assertDoesNotExist()
    }
}
