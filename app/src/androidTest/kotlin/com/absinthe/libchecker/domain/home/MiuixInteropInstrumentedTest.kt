package com.absinthe.libchecker.domain.home

import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.absinthe.libchecker.domain.home.ui.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MiuixInteropInstrumentedTest {
  @get:Rule
  val compose = createAndroidComposeRule<MainActivity>()

  @Test
  fun preferenceRecomposesAlongsideTheExistingHomeLayout() {
    val home = compose.activity
    val view = compose.runOnUiThread {
      ComposeView(home).apply {
        setContent {
          MiuixTheme {
            var enabled by remember { mutableStateOf(false) }
            SwitchPreference(
              title = "Miuix",
              summary = if (enabled) "Enabled" else "Disabled",
              checked = enabled,
              onCheckedChange = { enabled = it }
            )
          }
        }
        home.addContentView(this, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER))
      }
    }
    try {
      compose.onNodeWithText("Disabled").assertIsDisplayed()
      compose.onNodeWithText("Miuix").performClick()
      compose.onNodeWithText("Enabled").assertIsDisplayed()
    } finally {
      compose.runOnUiThread {
        home.findViewById<FrameLayout>(android.R.id.content).removeView(view)
      }
    }
    compose.runOnIdle { assertTrue(home.binding.viewpager.isShown) }
  }
}
