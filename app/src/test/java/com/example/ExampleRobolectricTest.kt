package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name is localized for English, Arabic, and French`() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("SpeedClean Pro", base.getString(R.string.app_name))

        val arConfig = Configuration(base.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("ar"))
        }
        val arContext = base.createConfigurationContext(arConfig)
        assertEquals("SpeedClean Pro", arContext.getString(R.string.app_name))

        val frConfig = Configuration(base.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("fr"))
        }
        val frContext = base.createConfigurationContext(frConfig)
        assertEquals("SpeedClean Pro", frContext.getString(R.string.app_name))
    }

    @Test
    fun `navigate across all primary tabs and settings without crashing`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("full_scan_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_cleaner").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("junk_scan_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_security").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("security_scan_folders_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_storage").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("storage_refresh_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_files").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("files_search_input").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_dashboard").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lang_option_ar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_dark").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_privacy_policy_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("privacy_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("full_scan_button").assertIsDisplayed()
    }
}
