package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import com.example.ui.viewmodel.AppViewModel

@RunWith(AndroidJUnit4::class)
@Config(instrumentedPackages = ["androidx.loader.content"])
class CrashTest2 {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testRegisterHospitalCrash() {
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
        
        // Click Hospital portal
        composeTestRule.onNodeWithText("Hospital").performClick()
        
        composeTestRule.waitForIdle()
        
        // Click Register
        composeTestRule.onNodeWithText("Register").performClick()
        
        composeTestRule.waitForIdle()
    }
}
