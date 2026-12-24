package com.absinthe.libchecker.domain.home.ui

import android.os.SystemClock
import android.view.animation.PathInterpolator
import androidx.core.view.ViewCompat
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.absinthe.libchecker.domain.app.list.ui.AppListFragment
import com.absinthe.libchecker.domain.home.presentation.HomeDestination
import com.absinthe.libchecker.domain.settings.ui.SettingsContainerFragment
import com.absinthe.libchecker.domain.snapshot.list.ui.SnapshotFragment
import com.absinthe.libchecker.domain.statistics.reference.ui.LibReferenceFragment
import com.absinthe.libchecker.ui.base.BaseListControllerFragment

private const val PAGE_EXIT_DURATION = 90L
private const val PAGE_EXIT_WITH_IME_DURATION = 220L
private const val PAGE_ENTER_DURATION = 160L
private const val PAGE_TRANSITION_OFFSET_DP = 20f
private val PAGE_EXIT_INTERPOLATOR = PathInterpolator(0.4f, 0f, 1f, 1f)
private val PAGE_ENTER_INTERPOLATOR = PathInterpolator(0f, 0f, 0.2f, 1f)

internal class HomePagerController(
  private val host: MainActivity,
  private val pager: ViewPager2,
  private val appearance: HomeAppearanceController,
  private val selected: (HomeDestination, Boolean) -> Unit,
  private val preview: (HomeDestination) -> Unit
) : ViewPager2.OnPageChangeCallback() {
  private var isPageTransitionRunning = false
  private var pendingPageIndex: Int? = null
  private var pendingSwap: Runnable? = null
  private var lastTap: Long? = null

  init {
    pager.adapter = object : FragmentStateAdapter(host) {
      override fun getItemCount() = HomeDestination.pageCount

      override fun createFragment(position: Int) = when (HomeDestination.requirePageIndex(position)) {
        HomeDestination.APP_LIST -> AppListFragment()
        HomeDestination.STATISTICS -> LibReferenceFragment()
        HomeDestination.SNAPSHOT -> SnapshotFragment()
        HomeDestination.SETTINGS -> SettingsContainerFragment()
      }
    }
    pager.isUserInputEnabled = false
    ViewCompat.setOnApplyWindowInsetsListener(pager) { _, insets -> insets }
    pager.registerOnPageChangeCallback(this)
  }

  override fun onPageSelected(position: Int) {
    syncSelection(animate = true)
  }

  // Restoring or interrupting a transition can change the checked item without a page callback.
  fun syncSelection(animate: Boolean = false) {
    lastTap = null
    val page = HomeDestination.requirePageIndex(pager.currentItem)
    selected(page, animate)
  }

  fun selectImmediately(page: HomeDestination) {
    cancelTransition()
    if (pager.currentItem != page.pageIndex) pager.setCurrentItem(page.pageIndex, false)
    syncSelection()
    appearance.appBar.updateAppbarContentUnderlap()
  }

  fun tap(page: HomeDestination) {
    val index = page.pageIndex
    if (isPageTransitionRunning || pager.currentItem != index) {
      lastTap = null
      preview(page)
      if (isPageTransitionRunning) pendingPageIndex = index else navigateToPage(index)
      return
    }
    val now = SystemClock.uptimeMillis()
    val previous = lastTap
    if (previous != null && now - previous <= 200L) {
      lastTap = null
      host.supportFragmentManager.fragments.filterIsInstance<BaseListControllerFragment<*>>()
        .singleOrNull { it.isResumed }?.returnToTop()
    } else {
      lastTap = now
    }
  }

  fun dispose() {
    pager.unregisterOnPageChangeCallback(this)
    cancelTransition()
  }

  private fun cancelTransition() {
    pendingSwap?.let { pager.removeCallbacks(it) }
    pendingSwap = null
    pager.animate().cancel()
    pager.animate().setUpdateListener(null)
    pager.alpha = 1f
    pager.translationX = 0f
    pendingPageIndex = null
    isPageTransitionRunning = false
  }

  private fun navigateToPage(index: Int) {
    isPageTransitionRunning = true
    appearance.appBar.updateAppbarContentUnderlap()
    val direction = if (index > pager.currentItem) 1f else -1f
    val offset = PAGE_TRANSITION_OFFSET_DP * pager.resources.displayMetrics.density
    // Switching the pager pauses the outgoing list and stops its inset updates. Keep it
    // resumed through the keyboard slide while the selected tab responds immediately.
    val closingIme = appearance.imeController?.miniActive == true
    pager.animate()
      .alpha(0f)
      .translationX(-direction * offset)
      .setDuration(if (closingIme) PAGE_EXIT_WITH_IME_DURATION else PAGE_EXIT_DURATION)
      .setInterpolator(PAGE_EXIT_INTERPOLATOR)
      .setUpdateListener { appearance.invalidateBackdrop() }
      .withEndAction {
        if (closingIme) {
          // The exit animator may finish in the same frame as an IME inset update.
          // Let that layout reach the outgoing list before ViewPager2 detaches it.
          val swap = Runnable {
            pendingSwap = null
            enterPage(index, direction * offset)
          }
          pendingSwap = swap
          pager.postOnAnimation(swap)
        } else {
          enterPage(index, direction * offset)
        }
      }
      .start()
  }

  private fun enterPage(index: Int, offset: Float) {
    val destination = pendingPageIndex ?: index
    pendingPageIndex = null
    pager.setCurrentItem(destination, false)
    pager.translationX = offset
    appearance.invalidateBackdrop()
    pager.animate()
      .alpha(1f)
      .translationX(0f)
      .setDuration(PAGE_ENTER_DURATION)
      .setInterpolator(PAGE_ENTER_INTERPOLATOR)
      .setUpdateListener { appearance.invalidateBackdrop() }
      .withEndAction(::finishPageTransition)
      .start()
  }

  private fun finishPageTransition() {
    isPageTransitionRunning = false
    appearance.invalidateBackdrop()
    val nextPageIndex = pendingPageIndex
    pendingPageIndex = null
    if (nextPageIndex != null && nextPageIndex != pager.currentItem) {
      preview(HomeDestination.requirePageIndex(nextPageIndex))
      navigateToPage(nextPageIndex)
      return
    }
    syncSelection(animate = true)
    appearance.appBar.updateAppbarContentUnderlap()
  }
}
