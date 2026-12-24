package com.absinthe.libchecker.domain.home.ui

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.home.presentation.HomeDestination
import com.absinthe.libchecker.domain.home.presentation.HomeNavigationState
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigationrail.NavigationRailView
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** The existing host still measures drag targets, anchors recent visits and animates IME/blur.
 * Only Compose renders the menu and receives tab input. Keep the native thumb behind it. */
internal fun NavigationBarView.installHomeNavigation(
  appearance: AppearanceSettingsRepository,
  content: @Composable () -> Unit
) {
  val anchors = findViewById<View>(R.id.navigation_app_list).parent as ViewGroup
  anchors.visibility = View.INVISIBLE
  anchors.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
  val bar = ComposeView(context)
  bar.setLibCheckerContent(appearance, content)
  addView(
    bar,
    FrameLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,
      if (this is NavigationRailView) ViewGroup.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT,
      Gravity.CENTER
    )
  )
}

@Composable
internal fun HomeNavigation(
  state: HomeNavigationState,
  rail: Boolean,
  floating: Boolean,
  mini: Boolean,
  padSidebar: Boolean,
  toggleSidebar: () -> Unit,
  statisticsIcon: Int,
  onSelect: (HomeDestination) -> Unit,
  onRecent: (HomeDestination) -> Unit
) {
  val items = HomeDestination.entries
  if (rail && !floating) {
    NavigationRail(
      modifier = Modifier.fillMaxWidth(),
      color = Color.Transparent,
      showDivider = false,
      defaultWindowInsetsPadding = false
    ) {
      items.forEach { page ->
        key(page) {
          NavigationRailItem(
            selected = state.destination == page,
            onClick = { onSelect(page) },
            icon = page.icon(statisticsIcon),
            label = page.label(),
            modifier = page.tabModifier(onRecent)
          )
        }
      }
    }
  } else if (padSidebar) {
    PadNavigation(state, statisticsIcon, true, toggleSidebar, onSelect, onRecent)
  } else if (floating && rail) {
    Column {
      items.forEach { page ->
        key(page) {
          FloatingNavigationBarItem(
            selected = state.destination == page,
            onClick = { onSelect(page) },
            icon = page.icon(statisticsIcon),
            label = page.label(),
            modifier = page.tabModifier(onRecent).fillMaxWidth().weight(1f)
          )
        }
      }
    }
  } else if (floating) {
    Row(
      Modifier.fillMaxWidth().height(if (mini) 48.dp else 64.dp).selectableGroup()
    ) {
      items.forEach { page ->
        val label = page.label()
        Column(
          modifier = Modifier.weight(1f).fillMaxHeight().then(page.tabModifier(onRecent))
            .selectable(state.destination == page, role = Role.Tab) { onSelect(page) },
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Image(
            page.icon(statisticsIcon),
            contentDescription = if (mini) label else null,
            modifier = Modifier.size(if (mini) 20.dp else 24.dp),
            colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface)
          )
          if (!mini) {
            Text(
              label,
              modifier = Modifier.padding(horizontal = 3.dp),
              color = MiuixTheme.colorScheme.onSurface,
              style = MiuixTheme.textStyles.body2.copy(fontSize = 12.sp, lineHeight = 16.sp),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }
  } else {
    NavigationBar(color = Color.Transparent, showDivider = false, defaultWindowInsetsPadding = false) {
      items.forEach { page ->
        key(page) {
          NavigationBarItem(
            selected = state.destination == page,
            onClick = { onSelect(page) },
            icon = page.icon(statisticsIcon),
            label = page.label(),
            modifier = page.tabModifier(onRecent)
          )
        }
      }
    }
  }
}

@Composable
private fun HomeDestination.label() = stringResource(
  when (this) {
    HomeDestination.APP_LIST -> R.string.title_app_list
    HomeDestination.STATISTICS -> R.string.title_statistics
    HomeDestination.SNAPSHOT -> R.string.title_snapshot
    HomeDestination.SETTINGS -> R.string.title_settings
  }
)

@Composable
private fun HomeDestination.icon(statisticsIcon: Int) = ImageVector.vectorResource(
  when (this) {
    HomeDestination.APP_LIST -> R.drawable.ic_app_list
    HomeDestination.STATISTICS -> statisticsIcon
    HomeDestination.SNAPSHOT -> R.drawable.ic_snapshot
    HomeDestination.SETTINGS -> R.drawable.ic_settings
  }
)

@Composable
private fun HomeDestination.tabModifier(onRecent: (HomeDestination) -> Unit): Modifier {
  val tab = Modifier.testTag("home_$name")
  val label = when (this) {
    HomeDestination.APP_LIST -> stringResource(R.string.recent_apps)
    HomeDestination.STATISTICS -> stringResource(R.string.recent_libraries)
    else -> return tab
  }
  val recent = rememberUpdatedState(onRecent)
  return tab.semantics {
    onLongClick(label) {
      recent.value(this@tabModifier)
      true
    }
  }.pointerInput(this) {
    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false)
      if (awaitLongPressOrCancellation(down.id) != null) {
        recent.value(this@tabModifier)
        // Consume release before the selectable item can also switch pages.
        do {
          val event = awaitPointerEvent(PointerEventPass.Initial)
          event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
      }
    }
  }
}

@Composable
private fun Modifier.navigationSurface(sidebar: Boolean = false): Modifier {
  val shape = if (sidebar) RoundedCornerShape(24.dp) else CircleShape
  val colors = MiuixTheme.colorScheme
  return clip(shape).background(colors.surface).border(0.8.dp, colors.onSurface.copy(alpha = 0.12f), shape)
}

@Composable
internal fun PadNavigation(
  state: HomeNavigationState,
  statisticsIcon: Int,
  expanded: Boolean,
  toggleSidebar: () -> Unit,
  onSelect: (HomeDestination) -> Unit,
  onRecent: (HomeDestination) -> Unit
) {
  if (expanded) {
    Column(
      Modifier.fillMaxSize().navigationSurface(sidebar = true).verticalScroll(rememberScrollState())
        .padding(12.dp).selectableGroup(),
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      SidebarButton(true, toggleSidebar)
      HomeDestination.entries.forEach { page ->
        page.PadTab(state, statisticsIcon, Modifier.fillMaxWidth(), onSelect, onRecent)
      }
    }
  } else {
    Row(
      Modifier.width(460.dp).height(54.dp).navigationSurface().padding(3.dp).selectableGroup(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      SidebarButton(false, toggleSidebar)
      HomeDestination.entries.forEach { page ->
        page.PadTab(state, null, Modifier.weight(1f), onSelect, onRecent)
      }
    }
  }
}

@Composable
private fun HomeDestination.PadTab(
  state: HomeNavigationState,
  statisticsIcon: Int?,
  modifier: Modifier,
  onSelect: (HomeDestination) -> Unit,
  onRecent: (HomeDestination) -> Unit
) {
  val selected = this == state.destination
  val tint = MiuixTheme.colorScheme.onSurface
  Row(
    modifier.height(48.dp).clip(CircleShape)
      .background(if (selected) tint.copy(alpha = 0.11f) else Color.Transparent)
      .then(tabModifier(onRecent)).selectable(selected, role = Role.Tab) { onSelect(this@PadTab) }
      .padding(horizontal = if (statisticsIcon == null) 4.dp else 16.dp),
    horizontalArrangement = if (statisticsIcon == null) Arrangement.Center else Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    if (statisticsIcon != null) {
      Image(icon(statisticsIcon), null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(tint))
    }
    Text(label(), color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

@Composable
private fun SidebarButton(expanded: Boolean, toggle: () -> Unit) {
  val label = stringResource(if (expanded) R.string.collapse_home_sidebar else R.string.expand_home_sidebar)
  val tint = MiuixTheme.colorScheme.onSurface
  Box(
    Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = label }
      .clickable(role = Role.Button, onClick = toggle),
    contentAlignment = Alignment.Center
  ) {
    Canvas(Modifier.size(24.dp)) {
      drawRoundRect(tint, Offset(1.dp.toPx(), 3.dp.toPx()), Size(22.dp.toPx(), 18.dp.toPx()), CornerRadius(4.dp.toPx()), Stroke(1.8.dp.toPx()))
      drawRoundRect(tint, Offset(4.dp.toPx(), 6.dp.toPx()), Size(5.dp.toPx(), 12.dp.toPx()), CornerRadius(1.dp.toPx()))
    }
  }
}
