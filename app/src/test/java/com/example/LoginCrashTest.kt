package com.example

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.core.app.ApplicationProvider
import com.example.ui.viewmodel.AppViewModel
import org.junit.Assert.*

@RunWith(AndroidJUnit4::class)
class LoginCrashTest {

    @Test
    fun testLogin() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<NutriMonitorApp>()
        val viewModel = AppViewModel()
        viewModel.login("test@test.com", "password")
        assertTrue(true)
    }
}
