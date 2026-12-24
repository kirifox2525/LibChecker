package com.absinthe.libchecker.domain.app.detail.ui.controller

import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.absinthe.libchecker.R
import com.absinthe.libchecker.annotation.NATIVE
import com.absinthe.libchecker.annotation.STATIC
import com.absinthe.libchecker.domain.app.detail.ui.DetailTabSpec
import com.absinthe.libchecker.domain.app.detail.ui.impl.DetailListFragment
import com.absinthe.libchecker.domain.app.detail.ui.impl.NativeAnalysisFragment
import com.absinthe.libchecker.domain.app.detail.ui.view.DetailTabsView
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository

class DetailTabController(
  private val activity: FragmentActivity,
  private val viewPager: ViewPager2,
  private val tabLayout: DetailTabsView,
  appearance: AppearanceSettingsRepository,
  private val onTabSelected: (Int, Int) -> Unit,
  private val onProcessTooltipTextChanged: (Int) -> Unit
) {

  private var state = DetailTabSpec()
  private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null
  private var session: Int? = null
  private var updatingTabs = false
  private var animatedSelection: Int? = null

  init {
    tabLayout.install(appearance, "detail_tabs") { key ->
      val owner = session ?: return@install
      val type = key.toIntOrNull() ?: return@install
      if (type !in state.types) return@install
      animatedSelection = type
      onTabSelected(owner, type)
    }
  }

  fun setup(
    packageName: String,
    session: Int,
    tabSpec: DetailTabSpec
  ) {
    reset()
    state = tabSpec
    this.session = session

    viewPager.adapter = object : FragmentStateAdapter(activity) {
      override fun getItemCount(): Int {
        return state.items.size
      }

      override fun createFragment(position: Int): Fragment {
        val tab = state.items[position]
        val page = if (tab.type == NATIVE) {
          NativeAnalysisFragment.newInstance(packageName)
        } else {
          DetailListFragment.newInstance(packageName, tab.type, tab.ability)
        }
        return page.also { it.pagerSession = session }
      }

      override fun getItemId(position: Int): Long {
        return (state.itemAt(position)?.type ?: NATIVE).toLong()
      }

      override fun containsItem(itemId: Long): Boolean {
        return state.items.any { it.type.toLong() == itemId }
      }
    }
    pageChangeCallback = object : ViewPager2.OnPageChangeCallback() {
      override fun onPageSelected(position: Int) {
        if (updatingTabs) return
        val type = state.itemAt(position)?.type ?: return
        onTabSelected(session, type)
      }
    }.also { viewPager.registerOnPageChangeCallback(it) }
  }

  fun render(selectedType: Int?, hasStatic: Boolean, staticTitle: () -> CharSequence) {
    // Ignore transient positions while inserting the static tab. Selection follows the type.
    updatingTabs = true
    try {
      val insertStatic = hasStatic && STATIC !in state.types
      if (insertStatic) {
        state = state.withStaticLibraryTab(staticTitle())
        viewPager.adapter?.notifyItemInserted(state.types.indexOf(STATIC))
      }
      val position = state.types.indexOf(selectedType)
      if (position >= 0) {
        if (viewPager.currentItem != position) {
          viewPager.setCurrentItem(position, !insertStatic && animatedSelection == selectedType)
        }
        onProcessTooltipTextChanged(getProcessTooltipTextRes(position))
      }
      tabLayout.render(state.items.map { DetailTabsView.Entry(it.type.toString(), it.title.toString()) }, selectedType?.toString())
      animatedSelection = null
    } finally {
      updatingTabs = false
    }
  }

  fun reset() {
    pageChangeCallback?.let { viewPager.unregisterOnPageChangeCallback(it) }
    pageChangeCallback = null
    session = null
    animatedSelection = null
    viewPager.adapter = null
    state = DetailTabSpec()
    tabLayout.render(emptyList(), null)
  }

  @StringRes
  private fun getProcessTooltipTextRes(position: Int): Int {
    return if (state.itemAt(position)?.type == NATIVE) {
      R.string.menu_split
    } else {
      R.string.menu_process
    }
  }
}
