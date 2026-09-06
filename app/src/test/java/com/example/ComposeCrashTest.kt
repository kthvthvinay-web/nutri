package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.example.ui.viewmodel.AppViewModel
import androidx.compose.runtime.CompositionLocalProvider

@RunWith(AndroidJUnit4::class)
class ComposeCrashTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testLoginClick() {
        val viewModel = AppViewModel()
        // We will just call the function directly without Compose to see if the viewmodel crashes
        viewModel.login("test@test.com", "password")
    }
}
