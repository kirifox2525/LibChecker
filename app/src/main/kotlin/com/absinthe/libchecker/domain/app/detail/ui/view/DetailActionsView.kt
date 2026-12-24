package com.absinthe.libchecker.domain.app.detail.ui.view

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.app.detail.model.AppDetailToolbarAction
import com.absinthe.libchecker.domain.app.detail.model.AppDetailToolbarItem
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.theme.LcSize
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

class DetailActionsView(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
  internal var actions by mutableStateOf(emptyList<AppDetailToolbarItem>())
  internal var count by mutableIntStateOf(0)

  internal fun install(appearance: AppearanceSettingsRepository, onAction: (AppDetailToolbarAction) -> Unit) {
    addView(
      ComposeView(context).apply {
        setLibCheckerContent(appearance) {
          if (actions.isEmpty()) return@setLibCheckerContent
          val colors = MiuixTheme.colorScheme
          Box(Modifier.fillMaxWidth().background(colors.background), contentAlignment = Alignment.Center) {
            Row(
              Modifier.widthIn(max = DetailMaxWidth).fillMaxWidth()
                .padding(horizontal = LcSize.pageInset)
                .horizontalScroll(rememberScrollState()),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Text(
                "${stringResource(R.string.items_count)} $count",
                modifier = Modifier.padding(end = 8.dp).testTag("detail_item_count"),
                color = colors.onSurfaceSecondary,
                style = MiuixTheme.textStyles.body2
              )
              actions.forEach { item ->
                IconButton(
                  onClick = { onAction(item.action) },
                  modifier = Modifier.size(LcSize.minTouch).testTag("detail_action_${item.action.name}"),
                  minWidth = LcSize.minTouch,
                  minHeight = LcSize.minTouch,
                  cornerRadius = 24.dp,
                  backgroundColor = colors.onSurface.copy(alpha = 0.05f)
                ) {
                  Icon(
                    painter = painterResource(item.iconRes),
                    contentDescription = item.label.toString(),
                    modifier = Modifier.size(22.dp),
                    tint = if (item.action == AppDetailToolbarAction.HARMONY_TOGGLE) Color.Unspecified else colors.onSurface
                  )
                }
              }
            }
          }
        }
      }
    )
  }
}
