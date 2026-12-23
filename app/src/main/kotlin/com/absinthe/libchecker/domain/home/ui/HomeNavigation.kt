package com.absinthe.libchecker.domain.home.ui

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.home.presentation.HomeDestination
import com.absinthe.libchecker.domain.home.presentation.HomeNavigationState
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigationrail.NavigationRailView
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem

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
  } else if (floating && rail) {
    androidx.compose.foundation.layout.Column {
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
    FloatingNavigationBar(
      modifier = Modifier.fillMaxWidth(),
      color = Color.Transparent,
      defaultWindowInsetsPadding = false,
      shadowElevation = 0.dp
    ) {
      Row(Modifier.fillMaxWidth()) {
        items.forEach { page ->
          key(page) {
            FloatingNavigationBarItem(
              selected = state.destination == page,
              onClick = { onSelect(page) },
              icon = page.icon(statisticsIcon),
              label = page.label(),
              modifier = page.tabModifier(onRecent).weight(1f).heightIn(min = 48.dp)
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
