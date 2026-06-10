package com.example.focus.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.focus.data.FocusDataStore
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** UI tests for [com.example.focus.ui.main.MainScreen]. */
class MainScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Before
  fun setup() {
    val dataStore = FocusDataStore(ApplicationProvider.getApplicationContext())
    composeTestRule.setContent {
      MainScreen(
        onItemClick = {},
        dataStore = dataStore
      )
    }
  }

  @Test
  fun focusText_exists() {
    composeTestRule.onNodeWithText("FOCUS").assertExists()
  }
}
