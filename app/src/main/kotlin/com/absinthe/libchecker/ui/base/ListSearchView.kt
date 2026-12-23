package com.absinthe.libchecker.ui.base

import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.appcompat.view.CollapsibleActionView
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.theme.LibCheckerTheme
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Toolbar owns expansion and Back. The page retains the query, never the action view. */
@Suppress("DEPRECATION")
internal class ListSearchView(
  context: Context,
  appearance: AppearanceSettingsRepository,
  initialQuery: String,
  suppressIme: Boolean
) : FrameLayout(context),
  CollapsibleActionView {
  var query by mutableStateOf(initialQuery)
    private set
  var onEdit: ((String) -> Unit)? = null
  private var requestKeyboard by mutableStateOf(!suppressIme)
  val feedbackIcon = ImageView(context).apply { setImageResource(R.drawable.ic_search) }

  init {
    val theme = appearance.appearance
    val content = ComposeView(context).apply {
      // Existing detail launchers clear focus on this editor before navigating.
      id = androidx.appcompat.R.id.search_src_text
      consumeWindowInsets = false
      // A toolbar replaces its menu many times during a single Activity lifecycle.
      // Use the default dispose-on-detach strategy, not the Activity's lifecycle.
      setContent {
        LibCheckerTheme(theme) {
          val focus = LocalFocusManager.current
          val tint = MiuixTheme.colorScheme.onSurfaceSecondary.toArgb()
          val hint = stringResource(R.string.search_hint)
          InputField(
            query = query,
            onQueryChange = ::edit,
            onSearch = { focus.clearFocus() },
            expanded = requestKeyboard,
            onExpandedChange = { if (it) requestKeyboard = true },
            label = hint,
            modifier = Modifier.fillMaxWidth().testTag("home_search").semantics { contentDescription = hint },
            leadingIcon = {
              AndroidView(
                factory = { feedbackIcon },
                update = { it.setColorFilter(tint) },
                modifier = Modifier.padding(start = 14.dp, end = 8.dp).size(20.dp)
              )
            }
          )
        }
      }
    }
    addView(content, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
  }

  fun edit(value: String) {
    if (query == value) return
    query = value
    onEdit?.invoke(value)
  }

  override fun onActionViewExpanded() = Unit

  override fun onActionViewCollapsed() {
    clearFocus()
    edit("")
    requestKeyboard = true
  }
}
