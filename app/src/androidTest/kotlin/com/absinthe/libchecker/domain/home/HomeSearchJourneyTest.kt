package com.absinthe.libchecker.domain.home

import android.os.SystemClock
import android.view.View
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.absinthe.libchecker.R
import com.absinthe.libchecker.constant.options.AdvancedOptions
import com.absinthe.libchecker.domain.app.detail.presentation.DetailViewModel
import com.absinthe.libchecker.domain.app.detail.ui.AppDetailActivity
import com.absinthe.libchecker.domain.app.list.ui.AdvancedMenuBSDFragment
import com.absinthe.libchecker.domain.app.list.ui.AppListFragment
import com.absinthe.libchecker.domain.app.repository.AppListSettingsRepository
import com.absinthe.libchecker.domain.app.sync.AppListSyncCoordinator
import com.absinthe.libchecker.domain.home.ui.MainActivity
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.adapter.AppAdapter
import com.absinthe.libchecker.ui.base.ListSearchView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.koin.androidx.viewmodel.ext.android.getViewModel
import org.koin.core.context.GlobalContext

class HomeSearchJourneyTest {
  @get:Rule val compose = createEmptyComposeRule()
  private val instrumentation = InstrumentationRegistry.getInstrumentation()

  @Test
  fun searchOpensMatchingDetailAndBackRestoresResult() {
    val target = instrumentation.targetContext.packageName
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      awaitInitialList(target)
      scenario.onActivity { home ->
        val search = home.binding.toolbar.menu.findItem(R.id.search)
        assertTrue(search.expandActionView())
        (search.actionView as ListSearchView).apply {
          edit(target)
          clearFocus()
        }
      }
      await("Search did not display $target") { matchingRow(target) != null }
      var top = 0
      scenario.onActivity {
        val row = requireNotNull(matchingRow(target))
        top = row.top - requireNotNull(it.appList()).paddingTop
      }
      compose.onNodeWithTag("app_row_$target").assertIsDisplayed().assertHasClickAction().performClick()
      await("Detail did not load $target") {
        val detail = resumed<AppDetailActivity>() ?: return@await false
        val model = ViewModelProvider(detail)[DetailViewModel::class.java]
        model.isPackageInfoAvailable() && model.packageName() == target &&
          detail.findViewById<View>(R.id.details_title)?.isShown == true
      }
      instrumentation.runOnMainSync {
        requireNotNull(resumed<AppDetailActivity>()).onBackPressedDispatcher.onBackPressed()
      }
      await("Back did not restore the filtered app row") { matchingRow(target) != null }
      scenario.onActivity { home ->
        val offset = requireNotNull(matchingRow(target)).top - requireNotNull(home.appList()).paddingTop
        assertEquals("Row offset relative to list content", top, offset)
      }
    }
  }

  @Test
  fun sortAndFilterPreviewCommitsOnlyOnDismiss() {
    val settings = GlobalContext.get().get<AppListSettingsRepository>()
    val original = settings.displayOptions
    try {
      ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        awaitInitialList(instrumentation.targetContext.packageName)
        scenario.onActivity { home ->
          assertTrue(home.binding.toolbar.menu.performIdentifierAction(R.id.advanced, 0))
        }
        fun option(label: Int) = compose.onNodeWithTag("app_option_$label").performScrollTo()
        option(R.string.adv_sort_by_time).performClick()
        option(R.string.adv_sort_by_time).assertIsSelected()
        option(R.string.adv_sort_by_name).assertIsNotSelected()
        option(R.string.adv_show_overlays).performClick()
        assertEquals("Preview must not rescan the list", original, settings.displayOptions)
        scenario.onActivity {
          it.supportFragmentManager.fragments.filterIsInstance<AdvancedMenuBSDFragment>().single().dismiss()
        }
        val sortMask = AdvancedOptions.SORT_BY_NAME or AdvancedOptions.SORT_BY_UPDATE_TIME or AdvancedOptions.SORT_BY_TARGET_API
        val expected = ((original and sortMask.inv()) or AdvancedOptions.SORT_BY_UPDATE_TIME) xor AdvancedOptions.SHOW_OVERLAYS
        await("Sort and filter did not commit together") { settings.displayOptions == expected }
      }
    } finally {
      settings.setDisplayOptions(original)
    }
  }

  @Test
  fun floatingNavigationClearsLastRowAndKeepsSearchInToolbar() {
    val settings = GlobalContext.get().get<AppearanceSettingsRepository>()
    val original = settings.isFloatingNavBar
    try {
      settings.isFloatingNavBar = true
      ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        awaitInitialList(instrumentation.targetContext.packageName)
        scenario.onActivity { home ->
          val list = checkNotNull(home.appList())
          list.scrollToPosition(checkNotNull(list.adapter).itemCount - 1)
          home.showNavigationView()
        }
        await("The final item should be reachable above navigation") {
          val home = resumed<MainActivity>() ?: return@await false
          val list = home.appList() ?: return@await false
          val last = list.findViewHolderForAdapterPosition(checkNotNull(list.adapter).itemCount - 1) ?: return@await false
          !list.isComputingLayout && last.itemView.bottom <= home.appListVisibleBottom(list)
        }
        scenario.onActivity { home ->
          val toolbar = home.binding.toolbar
          val search = checkNotNull(toolbar.findViewById<View>(R.id.search))
          assertTrue("Toolbar search must remain visible", search.isShown)
          assertTrue(search.performClick())
          assertTrue(toolbar.menu.findItem(R.id.search).isActionViewExpanded)
        }
      }
    } finally {
      settings.isFloatingNavBar = original
    }
  }

  private fun awaitInitialList(target: String) {
    val deadline = SystemClock.uptimeMillis() + 300_000
    var lastAdvance = SystemClock.uptimeMillis()
    var highestProgress = -1
    var status = ""
    do {
      var ready = false
      instrumentation.runOnMainSync {
        val home = resumed<MainActivity>()
        val progress = home?.getViewModel<AppListSyncCoordinator>()?.initProgress?.value
        if (progress != null && progress > highestProgress) {
          highestProgress = progress
          lastAdvance = SystemClock.uptimeMillis()
        }
        val adapter = home?.appList()?.adapter as? AppAdapter
        val searchVisible = home?.binding?.toolbar?.menu?.findItem(R.id.search)?.isVisible == true
        ready = searchVisible && adapter?.data?.any { it.packageName == target } == true
        status = "resumed=${home != null}, progress=$progress, rows=${adapter?.itemCount}, searchVisible=$searchVisible"
      }
      if (ready) return
      SystemClock.sleep(200)
      val now = SystemClock.uptimeMillis()
    } while (now < deadline && now - lastAdvance < 60_000)
    throw AssertionError("Initial scan did not display $target ($status, highestProgress=$highestProgress)")
  }

  private fun MainActivity.appList() = supportFragmentManager.fragments
    .filterIsInstance<AppListFragment>().singleOrNull { it.isResumed }?.binding?.list

  private fun matchingRow(target: String): View? {
    val home = resumed<MainActivity>() ?: return null
    val search = home.binding.toolbar.menu.findItem(R.id.search) ?: return null
    if (!search.isActionViewExpanded || (search.actionView as ListSearchView).query != target) return null
    val list = home.appList() ?: return null
    val adapter = list.adapter as? AppAdapter ?: return null
    if (adapter.data.any { !it.packageName.contains(target) } || list.isComputingLayout || list.isAnimating) return null
    val position = adapter.data.indexOfFirst { it.packageName == target }
    if (position < 0 || list.hasPendingAdapterUpdates()) return null
    return list.findViewHolderForAdapterPosition(position)?.itemView?.takeIf { it.isShown }
  }

  private inline fun <reified T> resumed(): T? = ActivityLifecycleMonitorRegistry.getInstance()
    .getActivitiesInStage(Stage.RESUMED).filterIsInstance<T>().singleOrNull()

  private fun await(message: String, condition: () -> Boolean) {
    val deadline = SystemClock.uptimeMillis() + 60_000
    do {
      var ready = false
      instrumentation.runOnMainSync { ready = condition() }
      if (ready) return
      SystemClock.sleep(50)
    } while (SystemClock.uptimeMillis() < deadline)
    throw AssertionError(message)
  }
}
