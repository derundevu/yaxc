package io.github.derundevu.yaxc

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.derundevu.yaxc.activity.SettingsActivity
import io.github.derundevu.yaxc.service.TProxyService
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsAppearanceTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun savingLanguageKeepsPreferencesAndTheSelectedTabOpen() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        check(context.packageName == "io.github.derundevu.yaxc.regression")
        check(!TProxyService.isActive())
        val settings = Settings(context)
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val oldLanguage = preferences.getString("languageTag", null)
        val oldRefresh = settings.refreshLinksOnOpen.takeIf { preferences.contains("refreshLinksOnOpen") }
        val localeManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)
        } else null
        val oldLocales = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && localeManager != null) {
            LocaleListCompat.wrap(localeManager.applicationLocales)
        } else {
            AppCompatDelegate.getApplicationLocales()
        }
        fun setLocales(locales: LocaleListCompat) {
            instrumentation.runOnMainSync {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && localeManager != null) {
                    localeManager.applicationLocales = LocaleList.forLanguageTags(locales.toLanguageTags())
                } else {
                    AppCompatDelegate.setApplicationLocales(locales)
                }
            }
        }
        try {
            settings.languageTag = "en"
            settings.refreshLinksOnOpen = false
            setLocales(LocaleListCompat.forLanguageTags("en"))
            ActivityScenario.launch(SettingsActivity::class.java).use {
                compose.onNodeWithText("App Language").performClick()
                compose.onNodeWithText("Russian (RU)").performClick()
                compose.onNodeWithTag("settings:tab:advanced").performClick()
                compose.onNodeWithContentDescription("Save").performClick()
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithText("Параметры")
                        .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
                }
                compose.onNodeWithTag("settings:tab:advanced").assertIsSelected()
                assertEquals("ru", settings.languageTag)
            }
        } finally {
            check(preferences.edit().putString("languageTag", oldLanguage).apply {
                if (oldRefresh == null) remove("refreshLinksOnOpen") else putBoolean("refreshLinksOnOpen", oldRefresh)
            }.commit())
            setLocales(oldLocales)
        }
    }
}
