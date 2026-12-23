package com.absinthe.libchecker.ui.base

import android.animation.ObjectAnimator
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.animation.doOnEnd
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import org.koin.android.ext.android.inject

internal class ListSearchDelegate(
  private val page: BaseListControllerFragment<*>,
  private val onQuery: (String) -> Unit
) {
  private val appearance by page.inject<AppearanceSettingsRepository>()
  private var item: MenuItem? = null
  private var searchFeedbackAnimator: ObjectAnimator? = null
  private var emptySearchQuery: String? = null
  val expanded get() = item?.isActionViewExpanded == true

  fun bind(menu: Menu, query: String, toolbarExpanded: Boolean, ready: Boolean, suppressIme: Boolean) {
    unbind()
    val state = initialListSearchState(query, toolbarExpanded)
    val suppress = shouldSuppressImeAfterSearchRestore(suppressIme, state.shouldExpand)
    val search = ListSearchView(page.requireContext(), appearance, state.query, suppress)
    val target = menu.findItem(R.id.search)
    item = target
    target.setShowAsAction(MenuItem.SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW or MenuItem.SHOW_AS_ACTION_IF_ROOM)
    target.actionView = search
    if (state.shouldExpand) target.expandActionView()
    target.isVisible = ready
    // Retained queries are initial state, not user edits (commands must never replay).
    search.onEdit = { value ->
      if (item === target && shouldHandleListSearchQueryChange(page.viewLifecycleOwnerLiveData.value?.lifecycle?.currentState)) {
        onQuery(value)
      }
    }
    if (suppress) {
      search.clearFocus()
      search.post {
        if (item !== target || !expanded || !page.isResumed) return@post
        search.clearFocus()
        val window = page.requireActivity().window
        WindowInsetsControllerCompat(window, window.decorView).hide(WindowInsetsCompat.Type.ime())
      }
    }
  }

  fun setVisible(visible: Boolean) {
    item?.isVisible = visible
  }

  fun cancelFeedback() {
    searchFeedbackAnimator?.cancel()
  }

  fun unbind() {
    (item?.actionView as? ListSearchView)?.onEdit = null
    item = null
    cancelFeedback()
    emptySearchQuery = null
  }

  fun onSearchResultsApplied(query: String, isEmpty: Boolean) {
    val searchItem = item ?: return
    val searchView = searchItem.actionView as? ListSearchView ?: return
    if (!page.isResumed || searchView.query != query) return
    if (query.isBlank() || !isEmpty) {
      emptySearchQuery = null
      searchFeedbackAnimator?.cancel()
      return
    }
    if (!searchItem.isActionViewExpanded || !searchView.hasFocus() || emptySearchQuery == query) return
    val icon = searchView.feedbackIcon
    if (!icon.isShown) return
    val bounds = icon.drawable?.bounds ?: return
    emptySearchQuery = query
    searchFeedbackAnimator?.cancel()
    // The AppCompat search vector's handle ends at (19.75, 19.75) in its 24x24 viewport.
    val handleTip = floatArrayOf(bounds.left + bounds.width() * 19.75f / 24f, bounds.top + bounds.height() * 19.75f / 24f)
    icon.imageMatrix.mapPoints(handleTip)
    icon.pivotX = icon.paddingLeft + handleTip[0]
    icon.pivotY = icon.paddingTop + handleTip[1]
    searchFeedbackAnimator = ObjectAnimator.ofFloat(
      icon,
      View.ROTATION,
      0f, -10f, 10f, -6f, 6f, -3f, 3f, 0f
    ).apply {
      duration = 420L
      interpolator = LinearInterpolator()
      doOnEnd {
        icon.rotation = 0f
        searchFeedbackAnimator = null
      }
    }
    searchFeedbackAnimator?.start()
    ViewCompat.performHapticFeedback(icon, HapticFeedbackConstantsCompat.REJECT)
  }
}

internal data class InitialListSearchState(
  val query: String,
  val shouldExpand: Boolean
)

internal fun initialListSearchState(
  retainedQuery: String,
  toolbarExpanded: Boolean
): InitialListSearchState {
  return InitialListSearchState(
    query = retainedQuery,
    shouldExpand = retainedQuery.isNotEmpty() || toolbarExpanded
  )
}

internal fun shouldHandleListSearchQueryChange(
  lifecycleState: Lifecycle.State?
): Boolean {
  return lifecycleState?.isAtLeast(Lifecycle.State.RESUMED) == true
}

internal fun shouldSuppressImeAfterSearchRestore(
  suppressImeOnNextSearchRestore: Boolean,
  shouldExpand: Boolean
): Boolean {
  return suppressImeOnNextSearchRestore && shouldExpand
}
