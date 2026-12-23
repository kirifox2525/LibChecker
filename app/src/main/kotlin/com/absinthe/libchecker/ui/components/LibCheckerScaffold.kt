package com.absinthe.libchecker.ui.components

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.absinthe.libchecker.ui.theme.LcSize
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * One per Compose root: Scaffold owns popups. An inset XML host keeps control of its window
 * unless this page occupies the full edge-to-edge window. Child content is already inset.
 */
@Composable
internal fun LibCheckerScaffold(
  title: String,
  modifier: Modifier = Modifier,
  edgeToEdge: Boolean = false,
  onNavigateUp: (() -> Unit)? = null,
  actions: @Composable RowScope.() -> Unit = {},
  content: @Composable () -> Unit
) {
  val insets = WindowInsets.safeDrawing
  if (edgeToEdge) {
    SystemBarIcons(lightSurface = MiuixTheme.colorScheme.surface.luminance() > 0.5f)
  }
  Scaffold(
    // SmallTopAppBar always pads for status bars, even with defaultWindowInsetsPadding off.
    // Mark an embedded host's insets consumed for the entire subtree, including the top bar.
    modifier = if (edgeToEdge) modifier else modifier.consumeWindowInsets(insets),
    contentWindowInsets = insets,
    topBar = {
      SmallTopAppBar(
        title = title,
        titlePadding = LcSize.pageInset,
        navigationIconPadding = 4.dp,
        modifier = Modifier.windowInsetsPadding(insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        defaultWindowInsetsPadding = false,
        navigationIcon = {
          if (onNavigateUp != null) {
            IconButton(onClick = onNavigateUp, modifier = Modifier.size(LcSize.minTouch)) {
              val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
              Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                contentDescription = stringResource(androidx.appcompat.R.string.abc_action_bar_up_description),
                modifier = Modifier.size(24.dp).scale(if (rtl) -1f else 1f, 1f),
                tint = MiuixTheme.colorScheme.onSurface
              )
            }
          }
        },
        actions = actions
      )
    }
  ) { padding ->
    Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
      content()
    }
  }
}

@Composable
private fun SystemBarIcons(lightSurface: Boolean) {
  val window = LocalActivity.current?.window ?: return
  DisposableEffect(window, lightSurface) {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    val status = controller.isAppearanceLightStatusBars
    val navigation = controller.isAppearanceLightNavigationBars
    controller.isAppearanceLightStatusBars = lightSurface
    controller.isAppearanceLightNavigationBars = lightSurface
    onDispose {
      controller.isAppearanceLightStatusBars = status
      controller.isAppearanceLightNavigationBars = navigation
    }
  }
}
