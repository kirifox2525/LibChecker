package com.absinthe.libchecker.ui.adapter

import android.content.Context
import android.graphics.Color
import android.view.ViewGroup
import com.absinthe.libchecker.database.entity.LCItem
import com.absinthe.libchecker.domain.app.list.model.AppListItemDisplay
import com.absinthe.libchecker.domain.app.list.model.AppListItemViewState
import com.absinthe.libchecker.domain.app.list.model.AppListRenderState
import com.absinthe.libchecker.domain.app.list.stableAppListItemIdForKey
import com.absinthe.libchecker.utils.extensions.dp
import com.absinthe.libchecker.utils.extensions.getColorByAttr
import com.absinthe.libchecker.utils.extensions.getColorStateListByAttr
import com.absinthe.libchecker.utils.extensions.setSmoothRoundCorner
import com.absinthe.libchecker.view.app.AppItemView
import com.chad.library.adapter.base.viewholder.BaseViewHolder

open class AppAdapter(
  private val cardMode: CardMode = CardMode.NORMAL
) : HighlightAdapter<LCItem>(AppListDiffUtil()) {

  internal var renderState = AppListRenderState()
    private set
  private val pendingItemViewStateCache = mutableMapOf<String, AppListItemViewState>()
  private var itemViewStyle: AppItemView.Style? = null

  override fun onCreateDefViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder {
    return createBaseViewHolder(
      AppItemView(context, getItemViewStyle(context)).apply {
        layoutParams = ViewGroup.MarginLayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.WRAP_CONTENT
        )
        if (cardMode == CardMode.DEMO) {
          setSmoothRoundCorner(20.dp)
          strokeColor = context.getColorByAttr(com.google.android.material.R.attr.colorOutlineVariant)
          setCardBackgroundColor(context.getColorStateListByAttr(com.google.android.material.R.attr.colorSurfaceContainerHigh))
        } else {
          radius = 0f
          if (cardMode == CardMode.TRANSPARENT) {
            setCardBackgroundColor(Color.TRANSPARENT)
          }
        }
      }
    )
  }

  override fun convert(holder: BaseViewHolder, item: LCItem) {
    bindDisplay(holder, createItemDisplay(item, getItemViewState(item)), identityOnly = false)
  }

  override fun convert(holder: BaseViewHolder, item: LCItem, payloads: List<Any>) {
    bindDisplay(holder, createItemDisplay(item, getItemViewState(item)), identityOnly = payloads.any { it === HIGHLIGHT_TEXT_PAYLOAD })
  }

  protected open fun bindDisplay(holder: BaseViewHolder, display: AppListItemDisplay, identityOnly: Boolean) {
    val root = holder.itemView as AppItemView
    if (identityOnly) root.setItemIdentityDisplay(display, highlightText) else root.setItemDisplay(display, highlightText)
  }

  override fun getItemId(position: Int): Long {
    if (data.isEmpty() || position >= data.size) {
      return super.getItemId(position)
    }
    return stableAppListItemIdForKey(data[position].packageName)
  }

  fun bind(
    state: AppListRenderState,
    refreshItems: Boolean = false
  ) {
    val shouldRefreshItems = shouldRefreshAppAdapterItems(
      previousState = renderState,
      newState = state,
      refreshItems = refreshItems,
      itemCount = data.size
    )
    renderState = state
    highlightText = state.highlightText
    pendingItemViewStateCache.clear()
    if (shouldRefreshItems) {
      notifyItemRangeChanged(0, data.size)
    }
  }

  fun notifyHighlightTextChanged() {
    if (data.isNotEmpty()) {
      notifyItemRangeChanged(0, data.size, HIGHLIGHT_TEXT_PAYLOAD)
    }
  }

  private fun getItemViewState(item: LCItem): AppListItemViewState {
    return renderState.itemViewStates[item.packageName]
      ?: pendingItemViewStateCache.getOrPut(item.packageName) {
        AppListItemViewState.createPending(
          context = context,
          item = item,
          options = renderState.fallbackDisplayOptions
        )
      }
  }

  protected fun getItemViewStyle(context: Context): AppItemView.Style {
    return itemViewStyle ?: AppItemView.Style.create(context).also {
      itemViewStyle = it
    }
  }

  private fun createItemDisplay(
    item: LCItem,
    viewState: AppListItemViewState
  ): AppListItemDisplay {
    return AppListItemDisplay.create(
      label = item.label,
      packageName = item.packageName,
      viewState = viewState,
      icon = renderState.iconFor(item.packageName),
      showMissingPackageStrikeThrough = viewState.isPackageMissing && cardMode != CardMode.DEMO,
      chips = renderState.itemChips[item.packageName].orEmpty()
    )
  }

  enum class CardMode {
    NORMAL,
    DEMO,
    TRANSPARENT
  }

  private companion object {
    private val HIGHLIGHT_TEXT_PAYLOAD = Any()
  }
}

internal fun shouldRefreshAppAdapterItems(
  previousState: AppListRenderState,
  newState: AppListRenderState,
  refreshItems: Boolean,
  itemCount: Int
): Boolean {
  return refreshItems && previousState != newState && itemCount > 0
}
