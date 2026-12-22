package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.NetworkModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Fleearn", appName)
  }

  @Test
  fun `main activity launches without crashing and normalized base url has https scheme`() {
    val baseUrl = NetworkModule.normalizedBaseUrl()
    assertEquals("https://250660.fleearnworkspace.workers.dev/", baseUrl)
    assertTrue("Base URL must start with https:// but was $baseUrl", baseUrl.startsWith("https://"))
    assertTrue("Base URL must end with / but was $baseUrl", baseUrl.endsWith("/"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("server_status_pill").assertIsDisplayed()
  }
}
