package com.absinthe.libchecker.domain.app.detail.ui.view

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.isVisible
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.theme.LcSize
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val DetailMaxWidth = 960.dp

/** A label is presentation, not a tab identifier. ABI names and analysis types use stable keys. */
class DetailTabsView(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
  internal data class Entry(val key: String, val label: String)

  internal var entries by mutableStateOf(emptyList<Entry>())
    private set
  internal var selectedKey by mutableStateOf<String?>(null)
    private set
  private var onSelected: (String) -> Unit = {}

  internal fun install(appearance: AppearanceSettingsRepository, tag: String, onSelected: (String) -> Unit) {
    this.onSelected = onSelected
    isVisible = false
    addView(
      ComposeView(context).apply {
        setLibCheckerContent(appearance) {
          val current = entries
          if (current.isNotEmpty()) {
            val colors = MiuixTheme.colorScheme
            val listState = rememberLazyListState()
            LaunchedEffect(current, selectedKey) {
              val index = current.indexOfFirst { it.key == selectedKey }
              if (index >= 0) {
                val layout = listState.layoutInfo
                val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
                if (item == null || item.offset < layout.viewportStartOffset ||
                  item.offset + item.size > layout.viewportEndOffset
                ) {
                  listState.scrollToItem(index)
                }
              }
            }
            Box(Modifier.fillMaxWidth().background(colors.background), contentAlignment = Alignment.Center) {
              Box(Modifier.widthIn(max = DetailMaxWidth).fillMaxWidth().testTag(tag)) {
                LazyRow(
                  state = listState,
                  modifier = Modifier.fillMaxWidth().selectableGroup(),
                  contentPadding = PaddingValues(horizontal = LcSize.pageInset, vertical = 4.dp),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  items(current, key = { it.key }) { entry ->
                    val selected = entry.key == selectedKey
                    Button(
                      onClick = { select(entry.key) },
                      modifier = Modifier.widthIn(max = 224.dp).semantics {
                        role = Role.Tab
                        this.selected = selected
                      },
                      minWidth = 62.dp,
                      minHeight = LcSize.minTouch,
                      cornerRadius = 28.dp,
                      insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                      colors = ButtonDefaults.buttonColors(
                        color = if (selected) colors.secondaryContainer else colors.secondaryVariant
                      )
                    ) {
                      Text(
                        entry.label,
                        color = if (selected) colors.onSurface else colors.onSurfaceSecondary,
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    )
  }

  internal fun render(items: List<Entry>, selected: String?) {
    entries = items
    selectedKey = selected
    isVisible = items.isNotEmpty()
  }

  internal fun select(key: String) {
    if (entries.any { it.key == key }) onSelected(key)
  }
}
