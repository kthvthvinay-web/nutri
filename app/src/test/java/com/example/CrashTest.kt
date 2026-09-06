package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import com.example.ui.viewmodel.AppViewModel

@RunWith(AndroidJUnit4::class)
@Config(instrumentedPackages = ["androidx.loader.content"])
class CrashTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testLoginCrash() {
        val viewModel = AppViewModel()
        val locManager = LocalizationManager(ApplicationProvider.getApplicationContext())
        locManager.setLanguage("en")
        viewModel.setScreen("LOGIN")
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLocalizationManager provides locManager) {
                MainAppScreen(appViewModel = viewModel)
            }
        }
        
        composeTestRule.waitForIdle()
        
        composeTestRule.onNodeWithTag("login_email").performTextInput("test@example.com")
        composeTestRule.onNodeWithTag("login_password").performTextInput("password")
        composeTestRule.onNodeWithTag("login_submit").performClick()
        
        composeTestRule.waitForIdle()
    }
}
