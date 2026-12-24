package com.absinthe.libchecker.domain.app.detail.ui.adapter

import android.view.ViewGroup
import androidx.compose.runtime.CompositionContext
import com.absinthe.libchecker.R
import com.absinthe.libchecker.annotation.LibType
import com.absinthe.libchecker.annotation.METADATA
import com.absinthe.libchecker.annotation.NATIVE
import com.absinthe.libchecker.annotation.PERMISSION
import com.absinthe.libchecker.annotation.STATIC
import com.absinthe.libchecker.constant.options.AdvancedOptions
import com.absinthe.libchecker.domain.app.detail.model.LibStringAction
import com.absinthe.libchecker.domain.app.detail.model.LibStringComponentItemDisplay
import com.absinthe.libchecker.domain.app.detail.model.LibStringItemChip
import com.absinthe.libchecker.domain.app.detail.model.LibStringItemDisplay
import com.absinthe.libchecker.domain.app.detail.model.LibStringMetadataItemDisplay
import com.absinthe.libchecker.domain.app.detail.model.LibStringNativeItemDisplay
import com.absinthe.libchecker.domain.app.detail.model.LibStringPermissionItemDisplay
import com.absinthe.libchecker.domain.app.detail.model.LibStringRenderState
import com.absinthe.libchecker.domain.app.detail.model.LibStringStaticItemDisplay
import com.absinthe.libchecker.domain.app.detail.model.isOptionEnabled
import com.absinthe.libchecker.domain.app.detail.resource.AppResourcePreview
import com.absinthe.libchecker.domain.app.detail.ui.view.DetailRowView
import com.absinthe.libchecker.domain.app.detail.ui.view.RuleChipIconCache
import com.absinthe.libchecker.ui.adapter.HighlightAdapter
import com.absinthe.libchecker.utils.UiUtils
import com.chad.library.adapter.base.viewholder.BaseViewHolder

class LibStringAdapter(
  @LibType private val type: Int,
  private val rowParent: () -> CompositionContext?,
  private val opensDetail: Boolean,
  // Broad component filters and reorders cost more to diff than to rebind the visible rows.
  internal val componentPage: Boolean = false,
  private val onAction: ((LibStringAction) -> Unit)? = null
) : HighlightAdapter<LibStringItemChip>(if (componentPage) null else LibStringDiffUtil()) {

  private var renderState = LibStringRenderState()
  private val fallbackProcessColors = mutableMapOf<String, Int>()
  private val metadataPreviews = mutableMapOf<MetadataPreviewKey, AppResourcePreview>()

  fun bind(
    state: LibStringRenderState,
    refreshItems: Boolean = false
  ) {
    val shouldRefreshItems = shouldRefreshLibStringAdapterItems(
      previousState = renderState,
      newState = state,
      refreshItems = refreshItems,
      itemCount = data.size
    )
    renderState = state
    highlightText = state.highlightText
    if (shouldRefreshItems) {
      notifyItemRangeChanged(0, data.size)
    }
  }

  fun preloadRuleChipIcons(items: List<LibStringItemChip>) {
    if (renderState.itemDisplayOptions.isOptionEnabled(AdvancedOptions.SHOW_MARKED_LIB)) {
      RuleChipIconCache.preload(context, items.asSequence().mapNotNull { it.rule })
    }
  }

  override fun onCreateDefViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder {
    val row = DetailRowView(parent.context, opensDetail)
    row.setParentCompositionContext(rowParent())
    return createBaseViewHolder(row)
  }

  override fun convert(holder: BaseViewHolder, item: LibStringItemChip) {
    val display = display(item)
    val preview = if (display is LibStringMetadataItemDisplay && display.resource != null && onAction != null) {
      { onAction.invoke(LibStringAction.MetadataResourceClicked(item, display)) }
    } else {
      null
    }
    val row = holder.itemView as DetailRowView
    row.setParentCompositionContext(rowParent())
    row.bind(
      DetailRowView.Render(
        display,
        highlightText,
        renderState.colorfulRuleIcon,
        holder.absoluteAdapterPosition == renderState.highlightPosition && renderState.highlightPosition != LibStringRenderState.NO_HIGHLIGHT_POSITION,
        preview
      )
    )
  }

  private fun display(item: LibStringItemChip): LibStringItemDisplay {
    val options = renderState.itemDisplayOptions
    return when (type) {
      NATIVE -> LibStringNativeItemDisplay.create(item, options)

      PERMISSION -> LibStringPermissionItemDisplay.create(item, options, context.getString(R.string.permission_not_granted))

      METADATA -> LibStringMetadataItemDisplay.create(
        item,
        options,
        context.getString(R.string.apk_preview_item_not_available),
        metadataPreviews[item.metadataPreviewKey()] ?: AppResourcePreview.Original
      )

      STATIC -> LibStringStaticItemDisplay.create(item, options)

      else -> {
        val processName = item.item.process.takeIf { renderState.processMode && !it.isNullOrEmpty() }
        val color = processName?.let { renderState.processColors[it] ?: fallbackProcessColors.getOrPut(it, UiUtils::getRandomColor) }
        LibStringComponentItemDisplay.create(item, type, options, renderState.processMode, color)
      }
    }
  }

  fun setMetadataPreview(
    item: LibStringItemChip,
    preview: AppResourcePreview
  ) {
    val key = item.metadataPreviewKey()
    if (preview == AppResourcePreview.Original) {
      metadataPreviews.remove(key)
    } else {
      metadataPreviews[key] = preview
    }
    data.indexOfFirst { it.metadataPreviewKey() == key }
      .takeIf { it >= 0 }
      ?.let(::notifyItemChanged)
  }

  private fun LibStringItemChip.metadataPreviewKey(): MetadataPreviewKey {
    return MetadataPreviewKey(
      name = item.name,
      resourceId = item.size,
      resourceType = labels.firstOrNull(),
      originalValue = item.source
    )
  }

  private data class MetadataPreviewKey(
    val name: String,
    val resourceId: Long,
    val resourceType: String?,
    val originalValue: String?
  )
}

internal fun shouldRefreshLibStringAdapterItems(
  previousState: LibStringRenderState,
  newState: LibStringRenderState,
  refreshItems: Boolean,
  itemCount: Int
): Boolean {
  return refreshItems && previousState != newState && itemCount > 0
}
