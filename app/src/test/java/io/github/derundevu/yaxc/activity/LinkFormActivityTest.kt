package io.github.derundevu.yaxc.activity

import android.os.Bundle

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.database.Link
import io.github.derundevu.yaxc.database.Profile
import io.github.derundevu.yaxc.dto.SubscriptionMetadata
import io.github.derundevu.yaxc.helper.SubscriptionHttpServer
import io.github.derundevu.yaxc.testing.RegressionApplication
import io.github.derundevu.yaxc.testing.RoomTestSupport
import io.github.derundevu.yaxc.testing.waitForAsyncState
import io.github.derundevu.yaxc.viewmodel.LinksManagerViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = RegressionApplication::class, sdk = [34], qualifiers = "en-rUS-w420dp-h900dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LinkFormActivityTest : RoomTestSupport() {
    override val useAndroidMainDispatcher = true
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun unsavedIntervalSurvivesRecreationThenSavesOfflineWithoutChangingProfilesOrIdentity() {
        val source = storedSource(30)
        val beforeProfiles = runBlocking { database.profileDao().linkProfiles(source.id) }
        val controller = open(source)
        try {
            interval().assertTextContains("30")
            interval().performScrollTo().performTextReplacement("90")
            controller.recreate()
            compose.waitForIdle()
            interval().assertTextContains("90")
            assertEquals(source, runBlocking { database.linkDao().find(source.id) })

            save(controller)
            assertEquals(source.copy(refreshIntervalMinutes = 90),
                runBlocking { database.linkDao().find(source.id) })
            assertEquals(beforeProfiles, runBlocking { database.profileDao().linkProfiles(source.id) })
            assertEquals(listOf(source.id), runBlocking { database.linkDao().orderedIds() })
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun savedInstanceStateRestoresUnsavedIntervalWithAFreshActivityAndViewModel() {
        val source = storedSource(30)
        var controller: ActivityController<LinksManagerActivity>? = open(source)
        try {
            interval().performScrollTo().performTextReplacement("120")
            val saved = Bundle()
            controller!!.pause().saveInstanceState(saved).stop().destroy()
            controller = null
            controller = Robolectric.buildActivity(LinksManagerActivity::class.java,
                LinksManagerActivity.openLink(app, source))
                .create(saved).start().restoreInstanceState(saved).resume().visible()
            compose.waitForIdle()
            interval().assertTextContains("120")
            assertFalse(controller.get().isFinishing)
            assertEquals(source, runBlocking { database.linkDao().find(source.id) })
            save(controller)
            assertEquals(source.copy(refreshIntervalMinutes = 120),
                runBlocking { database.linkDao().find(source.id) })
        } finally {
            controller?.pause()?.stop()?.destroy()
        }
    }

    @Test
    fun clearingOverrideSavesGlobalFallbackOfflineAndLeavesRefreshMetadataUntouched() {
        val source = storedSource(45)
        val controller = open(source)
        try {
            interval().performScrollTo().performTextReplacement("")
            save(controller)
            assertEquals(source.copy(refreshIntervalMinutes = null),
                runBlocking { database.linkDao().find(source.id) })
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun malformedOverflowAndBelowMinimumIntervalsCannotSaveButFifteenMinutesCan() {
        val source = storedSource(60)
        val controller = open(source)
        try {
            val state = ViewModelProvider(controller.get())[LinksManagerViewModel::class.java]
            for (value in listOf("abc", "2147483648", "9999999999999999999999", "15.5", "-1", "0", "14")) {
                interval().performScrollTo().performTextReplacement(value)
                compose.onNodeWithText(app.getString(R.string.updateSource)).assertIsDisplayed().performClick()
                compose.waitForIdle()
                assertFalse("value=$value", state.busy)
                assertFalse("value=$value", controller.get().isFinishing)
                assertEquals("value=$value", source, runBlocking { database.linkDao().find(source.id) })
                interval().assertTextContains(value)
            }
            interval().performScrollTo().performTextReplacement("15")
            save(controller)
            assertEquals(15, runBlocking { database.linkDao().find(source.id) }!!.refreshIntervalMinutes)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun convertingToManualHidesAndClearsSubscriptionOnlyInterval() {
        val source = storedSource(30)
        val controller = open(source)
        try {
            compose.onNodeWithText(app.getString(R.string.sourceKindManual)).performScrollTo().performClick()
            interval().assertDoesNotExist()
            save(controller)
            val manual = runBlocking { database.linkDao().find(source.id) }!!
            assertEquals("", manual.address)
            assertNull(manual.refreshIntervalMinutes)
            assertNull(manual.subscriptionMetadata)
            assertEquals(source.id, manual.id)
            assertEquals(1, runBlocking { database.profileDao().linkProfiles(source.id).size })
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun newHttpSourceRequiresConfirmationBeforeAnyRequestAndCancelKeepsTheDraftUnsaved() {
        SubscriptionHttpServer().use { server ->
            val controller = open(Link(name = "Synthetic HTTP source", address = server.url))
            try {
                compose.onNodeWithText(app.getString(R.string.createSource)).assertIsDisplayed().performClick()
                compose.onNodeWithText(app.getString(R.string.subscriptionHttpWarningTitle)).assertIsDisplayed()
                assertEquals(0, server.requestCount.get())
                assertTrue(runBlocking { database.linkDao().all().first().isEmpty() })
                controller.recreate()
                compose.waitForIdle()
                compose.onNodeWithText(app.getString(R.string.subscriptionHttpWarningTitle)).assertIsDisplayed()
                compose.onNodeWithText(app.getString(R.string.cancel)).performClick()
                compose.waitForIdle()
                assertEquals(0, server.requestCount.get())
                assertTrue(runBlocking { database.linkDao().all().first().isEmpty() })
                assertFalse(controller.get().isFinishing)
                compose.onNodeWithTag("source:address").assertTextContains(server.url)

                server.enqueue("""{"remarks":"Imported over HTTP","outbounds":[{"protocol":"freedom"}]}""")
                compose.onNodeWithText(app.getString(R.string.createSource)).assertIsDisplayed().performClick()
                compose.onNodeWithText(app.getString(R.string.subscriptionHttpConfirm)).performClick()
                compose.waitForAsyncState(10_000) { controller.get().isFinishing }
                assertEquals(1, server.requestCount.get())
                val saved = runBlocking { database.linkDao().all().first().single() }
                assertEquals(server.url, saved.address)
                assertEquals(1, runBlocking { database.profileDao().linkProfiles(saved.id).size })
            } finally {
                controller.pause().stop().destroy()
            }
        }
    }

    @Test
    fun changingAnHttpAddressRequiresFreshConsentButTheUnchangedSavedAddressDoesNot() {
        SubscriptionHttpServer().use { server ->
            val source = runBlocking {
                val link = Link(name = "Consented HTTP source", address = server.url)
                link.id = database.linkDao().insertAtEnd(link)
                link
            }
            val controller = open(source)
            try {
                val changedAddress = "${server.url}/changed"
                compose.onNodeWithTag("source:address").performScrollTo().performTextReplacement(changedAddress)
                compose.onNodeWithText(app.getString(R.string.updateSource)).assertIsDisplayed().performClick()
                compose.onNodeWithText(app.getString(R.string.subscriptionHttpWarningTitle)).assertIsDisplayed()
                compose.onNodeWithText(app.getString(R.string.cancel)).performClick()
                assertEquals(0, server.requestCount.get())
                assertEquals(source, runBlocking { database.linkDao().find(source.id) })

                compose.onNodeWithTag("source:address").performScrollTo().performTextReplacement(server.url)
                server.enqueue("""{"remarks":"Refreshed over HTTP","outbounds":[{"protocol":"freedom"}]}""")
                save(controller)
                compose.onNodeWithText(app.getString(R.string.subscriptionHttpWarningTitle)).assertDoesNotExist()
                assertEquals(1, server.requestCount.get())
                assertEquals(server.url, runBlocking { database.linkDao().find(source.id) }!!.address)
            } finally {
                controller.pause().stop().destroy()
            }
        }
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    @Config(qualifiers = "en-rUS-w1024dp-h576dp-television-mdpi")
    fun tvRefreshHandsFocusFromProgressCancelToReportClose() {
        SubscriptionHttpServer().use { server ->
            val source = runBlocking {
                val link = Link(name = "Synthetic refresh", address = server.url, type = Link.Type.Subscription)
                link.id = database.linkDao().insertAtEnd(link)
                link
            }
            val response = server.enqueue("""{"remarks":"New profile","outbounds":[{"protocol":"freedom"}]}""", held = true)
            val controller = Robolectric.buildActivity(
                LinksManagerActivity::class.java,
                LinksManagerActivity.refreshLink(app, source.id),
            ).setup().visible()
            try {
                compose.onNodeWithText(app.getString(R.string.cancel)).assertIsFocused()
                response.awaitRequest()
                response.release()

                val close = compose.onNodeWithText(app.getString(R.string.close))
                compose.waitForAsyncState(10_000) {
                    compose.onAllNodes(hasText(app.getString(R.string.close))).fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText(app.getString(R.string.cancel)).assertDoesNotExist()
                close.assertIsFocused()
                assertFalse(controller.get().isFinishing)
                close.performKeyInput { pressKey(Key.DirectionCenter) }
                compose.waitForAsyncState(10_000) { controller.get().isFinishing }
                assertEquals(1, server.requestCount.get())
            } finally {
                response.release()
                controller.pause().stop().destroy()
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w1280dp-h800dp-mdpi")
    fun tabletDialogConstrainsFieldWidthAndKeepsActionsPinned() {
        val controller = open(Link())
        try {
            val dialogBounds = compose.onNodeWithTag("source:dialog").assertIsDisplayed().getUnclippedBoundsInRoot()
            val dialogWidth = dialogBounds.right - dialogBounds.left
            assertTrue("Expected bounded tablet dialog width <= 560dp, was $dialogWidth", dialogWidth <= 561.dp)

            val addressBounds = compose.onNodeWithTag("source:address").assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue("Expected field width bounded inside dialog", (addressBounds.right - addressBounds.left) <= 540.dp)

            compose.onNodeWithText(app.getString(R.string.close)).assertIsDisplayed()
            compose.onNodeWithText(app.getString(R.string.createSource)).assertIsDisplayed()
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w420dp-h420dp-mdpi")
    fun shortSplitScreenKeepsButtonsPinnedAndPreservesDraftAcrossResize() {
        val controller = open(Link())
        try {
            val dialogBounds = compose.onNodeWithTag("source:dialog").assertIsDisplayed().getUnclippedBoundsInRoot()
            val closeBounds = compose.onNodeWithText(app.getString(R.string.close))
                .assertIsDisplayed().getUnclippedBoundsInRoot()
            val createBounds = compose.onNodeWithText(app.getString(R.string.createSource))
                .assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue("Dialog height exceeded 420dp split-screen window", dialogBounds.bottom <= 420.dp)
            assertTrue("Close button must stay inside short split-screen dialog", closeBounds.bottom <= dialogBounds.bottom)
            assertTrue("Create button must stay inside short split-screen dialog", createBounds.bottom <= dialogBounds.bottom)

            compose.onNodeWithTag("source:name").performScrollTo().performTextReplacement("Split Draft")
            compose.onNodeWithTag("source:address").performScrollTo().performTextReplacement("https://sub.example.invalid/feed")
            interval().performScrollTo().performTextReplacement("45")
            compose.onNodeWithTag("source:user-agent").performScrollTo().performTextReplacement("DraftAgent/2.0")
            compose.onNodeWithTag("source:x-hwid").performScrollTo().performTextReplacement("HWID-1234")
            compose.onNodeWithTag("source:custom-headers").performScrollTo().performTextReplacement("X-Draft: 1")

            RuntimeEnvironment.setQualifiers("en-rUS-w800dp-h1200dp-mdpi")
            controller.recreate()
            compose.waitForIdle()

            compose.onNodeWithTag("source:name").assertTextContains("Split Draft")
            compose.onNodeWithTag("source:address").assertTextContains("https://sub.example.invalid/feed")
            interval().assertTextContains("45")
            compose.onNodeWithTag("source:user-agent").assertTextContains("DraftAgent/2.0")
            compose.onNodeWithTag("source:x-hwid").assertTextContains("HWID-1234")
            compose.onNodeWithTag("source:custom-headers").assertTextContains("X-Draft: 1")

            RuntimeEnvironment.setQualifiers("en-rUS-w360dp-h460dp-mdpi")
            controller.recreate()
            compose.waitForIdle()

            compose.onNodeWithTag("source:name").assertTextContains("Split Draft")
            compose.onNodeWithTag("source:address").assertTextContains("https://sub.example.invalid/feed")
            interval().assertTextContains("45")
            compose.onNodeWithText(app.getString(R.string.createSource)).assertIsDisplayed()
            assertTrue(runBlocking { database.linkDao().all().first().isEmpty() })
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private fun interval() = compose.onNodeWithTag("source:refresh-interval")

    private fun open(source: Link): ActivityController<LinksManagerActivity> =
        Robolectric.buildActivity(LinksManagerActivity::class.java,
            LinksManagerActivity.openLink(app, source)).setup().visible().also {
            compose.waitForIdle()
        }

    private fun save(controller: ActivityController<LinksManagerActivity>) {
        compose.onNodeWithText(app.getString(R.string.updateSource)).assertIsDisplayed().performClick()
        compose.waitForAsyncState(10_000) { controller.get().isFinishing }
    }

    private fun storedSource(interval: Int): Link = runBlocking {
        val source = Link(
            name = "Stored subscription",
            address = "https://127.0.0.1:1/offline-subscription",
            type = Link.Type.Subscription,
            userAgent = "fixture-agent",
            xHwid = "fixture-hwid",
            customHeaders = "X-Fixture: kept",
            subscriptionMetadata = SubscriptionMetadata(updateIntervalMinutes = 240).toJsonString(),
            lastRefreshedAt = 123_456L,
            refreshIntervalMinutes = interval,
        )
        source.id = database.linkDao().insertAtEnd(source)
        database.profileDao().create(Profile(linkId = source.id, name = "Retained profile",
            config = """{"outbounds":[{"protocol":"freedom"}]}"""))
        source
    }
}
