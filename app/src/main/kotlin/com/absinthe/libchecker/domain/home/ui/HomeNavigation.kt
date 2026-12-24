package com.absinthe.libchecker.domain.home.ui

import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.home.presentation.HomeDestination
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.theme.LcSize
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigationrail.NavigationRailView
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Sidebar
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

// The native menu remains only as a measurement and recent-visit anchor.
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
  destination: HomeDestination,
  rail: Boolean,
  floating: Boolean,
  mini: Boolean,
  backdrop: Backdrop?,
  refract: Boolean,
  padSidebar: Boolean,
  toggleSidebar: () -> Unit,
  statisticsIcon: Int,
  onSelect: (HomeDestination) -> Unit,
  onRecent: (HomeDestination) -> Unit
) {
  if (rail) {
    NavigationRail(
      modifier = Modifier.fillMaxSize().then(if (floating) Modifier.clip(RoundedCornerShape(LcSize.cardRadius)) else Modifier),
      expanded = padSidebar,
      header = if (padSidebar) {
        (
          {
            Box(Modifier.fillMaxWidth().padding(start = 12.dp)) { SidebarButton(true, toggleSidebar) }
          }
          )
      } else {
        null
      },
      color = if (floating) MiuixTheme.colorScheme.surfaceContainer else MiuixTheme.colorScheme.surface,
      showDivider = false,
      defaultWindowInsetsPadding = false,
      minWidth = 0.dp
    ) {
      HomeDestination.entries.forEach { page ->
        key(page) {
          NavigationRailItem(
            selected = destination == page,
            onClick = { onSelect(page) },
            icon = page.icon(statisticsIcon),
            label = page.label(),
            modifier = page.tabModifier(onRecent)
          )
        }
      }
    }
  } else if (floating && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    HomeGlassNavigation(destination, mini, backdrop, refract, statisticsIcon, onSelect, onRecent)
  } else if (floating) {
    FloatingNavigationBar(
      modifier = Modifier.fillMaxWidth().height(if (mini) 56.dp else 64.dp).testTag("home_floating"),
      defaultWindowInsetsPadding = false,
      showDivider = true
    ) {
      HomeBarItems(destination, statisticsIcon, onSelect, onRecent, divider = false, mini = mini)
    }
  } else {
    HomeBarItems(destination, statisticsIcon, onSelect, onRecent, divider = backdrop == null)
  }
}

@Composable
private fun HomeBarItems(
  destination: HomeDestination,
  statisticsIcon: Int,
  onSelect: (HomeDestination) -> Unit,
  onRecent: (HomeDestination) -> Unit,
  divider: Boolean,
  mini: Boolean = false
) {
  NavigationBar(
    color = Color.Transparent,
    showDivider = divider,
    defaultWindowInsetsPadding = false,
    mode = if (mini) NavigationBarDisplayMode.IconOnly else NavigationBarDisplayMode.IconAndText
  ) {
    HomeDestination.entries.forEach { page ->
      key(page) {
        NavigationBarItem(
          selected = destination == page,
          onClick = { onSelect(page) },
          icon = page.icon(statisticsIcon),
          label = page.label(),
          modifier = page.tabModifier(onRecent)
        )
      }
    }
  }
}

@get:StringRes
internal val HomeDestination.labelRes get() = when (this) {
  HomeDestination.APP_LIST -> R.string.title_app_list
  HomeDestination.STATISTICS -> R.string.title_statistics
  HomeDestination.SNAPSHOT -> R.string.title_snapshot
  HomeDestination.SETTINGS -> R.string.title_settings
}

@Composable
internal fun HomeDestination.label() = stringResource(labelRes)

@Composable
internal fun HomeDestination.icon(statisticsIcon: Int) = ImageVector.vectorResource(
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
internal fun Modifier.recentRegions(inset: Dp, onRecent: (HomeDestination) -> Unit): Modifier {
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val recent = rememberUpdatedState(onRecent)
  val apps = stringResource(R.string.recent_apps)
  val libraries = stringResource(R.string.recent_libraries)
  return semantics {
    customActions = listOf(
      CustomAccessibilityAction(apps) {
        recent.value(HomeDestination.APP_LIST)
        true
      },
      CustomAccessibilityAction(libraries) {
        recent.value(HomeDestination.STATISTICS)
        true
      }
    )
  }.pointerInput(inset, isRtl) {
    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false)
      val insetPx = inset.toPx()
      val width = size.width - 2 * insetPx
      if (width <= 0) return@awaitEachGesture
      val x = if (isRtl) size.width - down.position.x else down.position.x
      val fraction = (x - insetPx) / width
      val index = (fraction * HomeDestination.entries.size).toInt()
      if (fraction < 0f || index !in 0..1) return@awaitEachGesture
      if (awaitLongPressOrCancellation(down.id) != null) {
        recent.value(HomeDestination.entries[index])
        do {
          val event = awaitPointerEvent(PointerEventPass.Initial)
          event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
      }
    }
  }
}

@Composable
internal fun PadTopNavigation(
  destination: HomeDestination,
  toggleSidebar: () -> Unit,
  onSelect: (HomeDestination) -> Unit,
  onRecent: (HomeDestination) -> Unit
) {
  FloatingToolbar(
    modifier = Modifier.width(460.dp),
    outSidePadding = PaddingValues(),
    shadowElevation = 0.dp,
    showDivider = true
  ) {
    Row(Modifier.padding(end = 3.dp), verticalAlignment = Alignment.CenterVertically) {
      SidebarButton(false, toggleSidebar)
      Box(Modifier.weight(1f).recentRegions(0.dp, onRecent)) {
        MiuixTheme(colors = MiuixTheme.colorScheme.copy(outline = Color.Transparent)) {
          TabRow(
            tabs = HomeDestination.entries.map { it.label() },
            selectedTabIndex = destination.ordinal,
            onTabSelected = { onSelect(HomeDestination.entries[it]) },
            modifier = Modifier.testTag("home_top_tabs"),
            colors = TabRowDefaults.tabRowColors(
              backgroundColor = Color.Transparent,
              contentColor = MiuixTheme.colorScheme.onSurface,
              selectedBackgroundColor = MiuixTheme.colorScheme.secondaryContainer
            ),
            height = 42.dp,
            minWidth = 76.dp,
            maxWidth = 132.dp,
            cornerRadius = 24.dp,
            itemSpacing = 0.dp
          )
        }
      }
    }
  }
}

@Composable
private fun SidebarButton(expanded: Boolean, toggle: () -> Unit) {
  IconButton(onClick = toggle, modifier = Modifier.size(LcSize.minTouch), minWidth = LcSize.minTouch, minHeight = LcSize.minTouch) {
    Icon(
      painter = rememberSymbolPainter(MiuixIcons.Symbol.Sidebar),
      contentDescription = stringResource(if (expanded) R.string.collapse_home_sidebar else R.string.expand_home_sidebar),
      modifier = Modifier.size(24.dp),
      tint = MiuixTheme.colorScheme.onSurface
    )
  }
}
