package com.absinthe.libchecker.domain.app.list.ui

import android.content.Context
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.app.list.model.AppListItemDisplay
import com.absinthe.libchecker.domain.app.list.model.AppListItemMetadataDisplay
import com.absinthe.libchecker.domain.app.list.model.buildAppListItemDescription
import com.absinthe.libchecker.ui.adapter.AppAdapter
import com.absinthe.libchecker.ui.theme.LcSize
import com.absinthe.libchecker.view.app.AppItemView
import com.absinthe.libchecker.view.app.AppListIconView
import com.chad.library.adapter.base.viewholder.BaseViewHolder
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Keep the same stable IDs, diff commits and prefetch window as the other app-list consumers. */
internal class AppListRowAdapter(private val parentContext: () -> CompositionContext?) : AppAdapter() {
  override fun onCreateDefViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder {
    val row = AppListRowView(parent.context, getItemViewStyle(parent.context))
    row.setParentCompositionContext(parentContext())
    return createBaseViewHolder(row)
  }

  override fun bindDisplay(holder: BaseViewHolder, display: AppListItemDisplay, identityOnly: Boolean) {
    (holder.itemView as AppListRowView).bind(display, highlightText)
  }
}

/** The default pooling strategy keeps a composition only while RecyclerView can reuse it. */
internal class AppListRowView(context: Context, private val style: AppItemView.Style) : AbstractComposeView(context) {
  private var display by mutableStateOf<AppListItemDisplay?>(null)
  private var query by mutableStateOf("")
  var icon: AppListIconView? = null
    private set

  init {
    // Android 10 dispatches the remaining insets to siblings, including full-screen overlays.
    consumeWindowInsets = false
    layoutParams = ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
  }

  fun bind(item: AppListItemDisplay, highlight: String) {
    // Bind on the same frame as the holder, even on a rebind with an equal display after recycling.
    icon?.setIconDisplay(item.icon)
    display = item
    query = highlight
  }

  @Composable
  override fun Content() {
    val item = display ?: return
    val pin = stringResource(R.string.shortcuts_pin)
    val description = buildAppListItemDescription(item.identity.contentDescription, item.chips.joinToString())
    AppListRow(
      item,
      query,
      Modifier.clearAndSetSemantics {
        testTag = "app_row_${item.identity.packageName}"
        contentDescription = description
        role = Role.Button
        onClick { performClick() }
        onLongClick(pin) { performAccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, null) }
      }.clickable { performClick() }
    ) {
      // The existing drag/pin flow needs the exact displayed Drawable, including its placeholder.
      AndroidView(
        factory = {
          AppListIconView(it, style).also { view ->
            icon = view
            view.setIconDisplay(item.icon)
          }
        },
        modifier = Modifier.size(LcSize.listIcon),
        onRelease = {
          it.resetIconToPlaceholder()
          icon = null
        },
        update = {}
      )
    }
  }
}

@Composable
internal fun AppListRow(
  item: AppListItemDisplay,
  query: String,
  modifier: Modifier = Modifier,
  icon: @Composable () -> Unit
) {
  val identity = item.identity
  val metadata = item.metadata
  val colors = MiuixTheme.colorScheme
  val strike = if (identity.showMissingPackageStrikeThrough) TextDecoration.LineThrough else null
  val subdued = colors.onSurfaceSecondary
  Row(
    modifier.fillMaxWidth().heightIn(min = LcSize.minRow).padding(horizontal = LcSize.pageInset, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(LcSize.groupGap)
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
      icon()
      if (metadata.useDetachedAbiBadges && metadata.largeAbiBadgeRes != 0) AbiBadges(metadata)
    }
    Column(Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
          text = highlighted(identity.label, query, colors.primary),
          modifier = Modifier.weight(1f, fill = false),
          style = MiuixTheme.textStyles.main.copy(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, textDecoration = strike),
          color = colors.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        when (metadata.packageBadge) {
          AppListItemMetadataDisplay.PackageBadge.Harmony -> Image(
            painterResource(R.drawable.ic_harmonyos_logo),
            null,
            Modifier.size(18.dp).background(colors.secondaryContainer, CircleShape).padding(2.dp)
          )

          AppListItemMetadataDisplay.PackageBadge.Frozen -> Image(
            painterResource(R.drawable.ic_disabled_package),
            null,
            Modifier.size(16.dp),
            colorFilter = ColorFilter.tint(subdued)
          )

          null -> Unit
        }
      }
      Text(
        text = highlighted(identity.packageName, query, colors.primary),
        style = MiuixTheme.textStyles.body2.copy(fontSize = 13.sp, lineHeight = 17.sp, textDecoration = strike),
        color = subdued,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      val detail = MiuixTheme.textStyles.body2.copy(fontSize = 12.sp, lineHeight = 16.sp)
      Text(metadata.versionInfo, style = detail, color = subdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!metadata.useDetachedAbiBadges && metadata.abiBadgeRes != 0) AbiBadges(metadata)
        Text(metadata.abiInfo.toString(), style = detail, color = subdued, maxLines = 2, overflow = TextOverflow.Ellipsis)
      }
      if (item.chips.isNotEmpty()) {
        FlowRow(
          modifier = Modifier.padding(top = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          item.chips.forEach { label ->
            Text(
              label,
              modifier = Modifier.background(colors.tertiaryContainer, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
              style = detail,
              color = colors.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AbiBadges(metadata: AppListItemMetadataDisplay) {
  val colors = MiuixTheme.colorScheme
  val detached = metadata.useDetachedAbiBadges
  val badge = if (detached) metadata.largeAbiBadgeRes else metadata.abiBadgeRes
  val tint = when {
    !metadata.tintAbiLabels -> colors.onSurfaceSecondary
    metadata.isAbiBadge64Bit -> colors.primary
    else -> colors.error
  }
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
    Image(painterResource(badge), null, Modifier.size(24.dp, 16.dp), colorFilter = ColorFilter.tint(tint))
    if (metadata.showMultiArchBadge) {
      val multi = if (detached) R.drawable.ic_abi_label_multi_arch else R.drawable.ic_multi_arch
      Image(painterResource(multi), null, if (detached) Modifier.size(24.dp, 16.dp) else Modifier.size(13.dp), colorFilter = ColorFilter.tint(colors.onSurfaceSecondary))
    }
  }
}

private fun highlighted(text: String, query: String, color: Color) = buildAnnotatedString {
  append(text)
  if (query.isNotBlank()) {
    val start = text.indexOf(query, ignoreCase = true)
    if (start >= 0) addStyle(SpanStyle(color = color), start, start + query.length)
  }
}
