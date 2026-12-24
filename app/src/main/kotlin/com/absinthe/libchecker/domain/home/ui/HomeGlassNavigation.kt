package com.absinthe.libchecker.domain.home.ui

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.absinthe.libchecker.domain.home.presentation.HomeDestination
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.material.GlassDefaults

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun HomeGlassNavigation(
  destination: HomeDestination,
  mini: Boolean,
  backdrop: Backdrop?,
  refract: Boolean,
  statisticsIcon: Int,
  onSelect: (HomeDestination) -> Unit,
  onRecent: (HomeDestination) -> Unit
) {
  val style = GlassDefaults.Style
  GlassNavigationBar(
    items = HomeDestination.entries.map { page ->
      val label = page.label()
      GlassNavigationItem(icon = page.icon(statisticsIcon), label = label.takeUnless { mini }, contentDescription = label)
    },
    selectedIndex = destination.ordinal,
    onSelect = { onSelect(HomeDestination.entries[it]) },
    backdrop = backdrop,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("home_floating")
      .recentRegions(GlassNavigationBarDefaults.ContentPaddingHorizontal, onRecent),
    defaultWindowInsetsPadding = false,
    height = if (mini) 56.dp else 64.dp,
    style = if (refract) {
      style
    } else {
      style.copy(
        refract = style.refract.copy(ior = 1f),
        reflect = style.reflect.copy(strength = 0f, lighten = 0f)
      )
    }
  )
}
