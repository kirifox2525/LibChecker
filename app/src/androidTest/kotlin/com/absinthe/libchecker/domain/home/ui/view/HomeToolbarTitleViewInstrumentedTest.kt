package com.absinthe.libchecker.domain.home.ui.view

import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.home.homeTab
import com.absinthe.libchecker.domain.home.model.HomeToolbarTitleState
import com.absinthe.libchecker.domain.home.presentation.HomeDestination
import com.absinthe.libchecker.domain.home.ui.MainActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.yukonga.miuix.kmp.theme.MiuixTheme

@RunWith(AndroidJUnit4::class)
class HomeToolbarTitleViewInstrumentedTest {
  @get:Rule val compose = createAndroidComposeRule<MainActivity>()

  @Test
  fun longTitleLeavesRoomForLoadingAndUpdatesWhenTheTabChanges() {
    val longTitle = HomeToolbarTitleState("Applications ".repeat(10))
    val state = mutableStateOf(longTitle)
    val activity = compose.activity
    compose.runOnIdle {
      val preview = ComposeView(activity).apply {
        setContent {
          MiuixTheme {
            Box(Modifier.width(160.dp).testTag("preview")) {
              HomeToolbarTitle(state.value, showBuildLabel = false)
            }
          }
        }
      }
      activity.addContentView(preview, ViewGroup.LayoutParams(-2, -2))
    }
    fun node(tag: String) = compose.onNode(hasTestTag(tag) and hasAnyAncestor(hasTestTag("preview")))
    fun titleLayout(): TextLayoutResult {
      val results = mutableListOf<TextLayoutResult>()
      node("home_title").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(results)) }
      return results.single()
    }
    node("home_loading").assertDoesNotExist()
    val full = node("home_title").getUnclippedBoundsInRoot()
    compose.runOnIdle { state.value = longTitle.withLoading(true) }
    val title = node("home_title").getUnclippedBoundsInRoot()
    val loading = node("home_loading").assertIsDisplayed().getUnclippedBoundsInRoot()
    assertTrue(titleLayout().isLineEllipsized(0))
    assertTrue(title.right - title.left < full.right - full.left)
    assertTrue(title.right <= loading.left && loading.right <= full.right)
    compose.runOnIdle { state.value = HomeToolbarTitleState("Apps", isLoading = true) }
    node("home_title").assertTextEquals("Apps")
    assertTrue(!titleLayout().isLineEllipsized(0))
  }

  @Test
  fun tabsFollowPagerAndExpandedSearchReceivesEdits() {
    val home = compose.activity
    for (destination in HomeDestination.entries.asReversed()) {
      val index = destination.ordinal
      val tab = compose.homeTab(destination)
      tab.assertIsDisplayed().performClick()
      compose.waitUntil(10000) { compose.runOnIdle { home.binding.viewpager.currentItem == index && home.binding.viewpager.alpha == 1f } }
      tab.assertIsSelected()
    }
    compose.waitUntil(30000) {
      compose.runOnIdle { home.binding.toolbar.menu.findItem(R.id.search)?.isVisible == true }
    }
    compose.runOnIdle {
      assertEquals(false, home.binding.viewpager.isUserInputEnabled)
      home.binding.toolbar.menu.findItem(R.id.search).expandActionView()
    }
    val field = compose.onNodeWithTag("home_search")
    field.assertIsDisplayed().performTextReplacement("android")
    assertEquals("android", field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    val title = compose.onNodeWithTag("home_title")
    if (home.binding.navView is BottomNavigationView) {
      compose.waitUntil(5_000) { !title.isDisplayed() }
    }
    compose.runOnIdle { home.binding.toolbar.collapseActionView() }
    field.assertDoesNotExist()
    if (home.binding.navView is BottomNavigationView) compose.waitUntil(5_000) { title.isDisplayed() }
  }
}
