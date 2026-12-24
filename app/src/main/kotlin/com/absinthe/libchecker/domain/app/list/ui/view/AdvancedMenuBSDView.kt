package com.absinthe.libchecker.domain.app.list.ui.view

import android.content.Context
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.rememberNestedScrollInteropConnection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.absinthe.libchecker.R
import com.absinthe.libchecker.constant.options.AdvancedOptions
import com.absinthe.libchecker.domain.app.list.model.AdvancedMenuAction
import com.absinthe.libchecker.domain.app.list.model.AdvancedMenuBottomSheetState
import com.absinthe.libchecker.domain.app.list.model.AdvancedMenuLayoutItem
import com.absinthe.libchecker.domain.app.list.model.AppListItemDisplay
import com.absinthe.libchecker.domain.app.list.model.AppListItemViewState
import com.absinthe.libchecker.domain.app.list.model.buildAdvancedMenuLayoutItems
import com.absinthe.libchecker.domain.app.list.ui.AppListRow
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.app.MenuOptionItem
import com.absinthe.libchecker.ui.theme.LcSize
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import com.absinthe.libchecker.utils.extensions.dp as px
import com.absinthe.libchecker.view.app.AppIconPlaceholder
import com.absinthe.libchecker.view.app.BottomSheetScaffoldView
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

class AdvancedMenuBSDView(context: Context, appearance: AppearanceSettingsRepository) : BottomSheetScaffoldView(context) {
  private var state by mutableStateOf<AdvancedMenuBottomSheetState?>(null)
  private var onAction: (AdvancedMenuAction) -> Unit = {}

  init {
    setPadding(16.px, 16.px, 16.px, 0)
    header.title.text = context.getString(R.string.advanced_menu)
    addContentView(
      ComposeView(context).apply {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        setLibCheckerContent(appearance) {
          state?.let { AdvancedOptionsContent(it, onAction) }
        }
      }
    )
  }

  fun bind(state: AdvancedMenuBottomSheetState, onAction: (AdvancedMenuAction) -> Unit) {
    this.onAction = onAction
    this.state = state
  }
}

private val sortChoices = listOf(
  AdvancedOptions.SORT_BY_NAME to R.string.adv_sort_by_name,
  AdvancedOptions.SORT_BY_UPDATE_TIME to R.string.adv_sort_by_time,
  AdvancedOptions.SORT_BY_TARGET_API to R.string.adv_sort_by_target_version
)
private val sortMask = sortChoices.fold(0) { mask, choice -> mask or choice.first }

@Composable
internal fun AdvancedOptionsContent(state: AdvancedMenuBottomSheetState, onAction: (AdvancedMenuAction) -> Unit) {
  Column(
    Modifier.fillMaxWidth()
      .nestedScroll(rememberNestedScrollInteropConnection())
      .verticalScroll(rememberScrollState())
      .padding(bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    remember { buildAdvancedMenuLayoutItems() }.forEach { section ->
      when (section) {
        AdvancedMenuLayoutItem.AppDemo -> {
          SectionLabel(R.string.adv_app_appearance)
          val context = LocalContext.current
          val preview = remember(state.displayOptions, context) {
            val item = state.demoItem
            AppListItemDisplay.create(
              item.label,
              item.packageName,
              AppListItemViewState.createPending(context, item, state.displayOptions),
              showMissingPackageStrikeThrough = false
            )
          }
          Card(Modifier.fillMaxWidth(), cornerRadius = LcSize.cardRadius) {
            AppListRow(preview, "") {
              AndroidView(
                factory = { ImageView(it).apply { setImageDrawable(AppIconPlaceholder.newDrawable(it)) } },
                modifier = Modifier.size(LcSize.listIcon)
              )
            }
          }
        }

        AdvancedMenuLayoutItem.ViewOptions -> Options(state.viewOptions, onAction)

        AdvancedMenuLayoutItem.Sort -> {
          SectionLabel(R.string.adv_sort_mode)
          val selected = sortChoices.firstOrNull { state.displayOptions and it.first != 0 }?.first ?: AdvancedOptions.SORT_BY_NAME
          FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            sortChoices.forEach { (flag, title) ->
              Option(
                title,
                selected == flag,
                Modifier.selectable(selected == flag, role = Role.RadioButton) {
                  if (selected != flag) onAction(AdvancedMenuAction.SortChanged((state.displayOptions and sortMask.inv()) or flag))
                }
              )
            }
          }
        }

        AdvancedMenuLayoutItem.FilterOptions -> {
          SectionLabel(R.string.adv_app_filter)
          Options(state.filterOptions.take(3), onAction)
          Options(state.filterOptions.drop(3), onAction)
        }
      }
    }
  }
}

@Composable
private fun SectionLabel(title: Int) {
  SmallTitle(
    text = stringResource(title),
    modifier = Modifier.semantics { heading() },
    insideMargin = PaddingValues(top = 8.dp, bottom = 2.dp),
    textColor = MiuixTheme.colorScheme.onSurfaceSecondary
  )
}

@Composable
private fun Options(items: List<MenuOptionItem>, onAction: (AdvancedMenuAction) -> Unit) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    items.forEach { item ->
      Option(
        item.labelRes,
        item.isChecked,
        Modifier.toggleable(item.isChecked, role = Role.Checkbox) { checked ->
          onAction(AdvancedMenuAction.DisplayOptionChanged(item, checked))
        }
      )
    }
  }
}

@Composable
private fun Option(title: Int, checked: Boolean, action: Modifier) {
  val colors = MiuixTheme.colorScheme
  Box(
    modifier = Modifier.testTag("app_option_$title").clip(CircleShape).then(action).heightIn(min = LcSize.minTouch),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = stringResource(title),
      modifier = Modifier.background(if (checked) colors.primary else colors.secondaryContainer, CircleShape)
        .padding(horizontal = 14.dp, vertical = 9.dp),
      color = if (checked) colors.onPrimary else colors.onSurface,
      style = MiuixTheme.textStyles.body2
    )
  }
}
