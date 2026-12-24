package com.absinthe.libchecker.domain.app.detail.ui.view

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.rememberNestedScrollInteropConnection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.absinthe.libchecker.R
import com.absinthe.libchecker.annotation.ACTIVITY
import com.absinthe.libchecker.domain.app.detail.model.ComponentMenuState
import com.absinthe.libchecker.domain.app.detail.model.LibStringComponentItemDisplay
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.app.MenuOptionItem
import com.absinthe.libchecker.ui.theme.LcSize
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import com.absinthe.libchecker.utils.extensions.dp as px
import com.absinthe.libchecker.view.app.BottomSheetScaffoldView
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.preference.SwitchPreference

class ComponentMenuView(context: Context, appearance: AppearanceSettingsRepository) : BottomSheetScaffoldView(context) {
  private var state by mutableStateOf<ComponentMenuState?>(null)
  private var onChanged: (MenuOptionItem, Boolean) -> Unit = { _, _ -> }

  init {
    setPaddingRelative(16.px, 12.px, 16.px, 0)
    header.title.setText(R.string.advanced_menu)
    addContentView(
      ComposeView(context).apply {
        setLibCheckerContent(appearance) {
          val current = state ?: return@setLibCheckerContent
          Column(
            Modifier.fillMaxWidth().nestedScroll(rememberNestedScrollInteropConnection())
              .verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Card(Modifier.fillMaxWidth(), cornerRadius = LcSize.cardRadius) {
              current.componentDemoItems.forEach { item ->
                val display = LibStringComponentItemDisplay.create(item, ACTIVITY, current.itemDisplayOptions, false)
                DetailRowContent(DetailRowView.Render(display, "", current.colorfulRuleIcon, false))
              }
            }
            Card(Modifier.fillMaxWidth(), cornerRadius = LcSize.cardRadius) {
              current.componentOptions.forEach { option ->
                SwitchPreference(
                  title = stringResource(option.labelRes),
                  checked = option.isChecked,
                  onCheckedChange = { onChanged(option, it) }
                )
              }
            }
          }
        }
      }
    )
  }

  fun bind(state: ComponentMenuState, onChanged: (MenuOptionItem, Boolean) -> Unit) {
    this.onChanged = onChanged
    this.state = state
  }
}
