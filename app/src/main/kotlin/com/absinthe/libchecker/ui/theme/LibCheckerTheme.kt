package com.absinthe.libchecker.ui.theme

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.absinthe.libchecker.domain.settings.appearance.NightModeResolver
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettings
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.utils.OsUtils
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

internal object LcSize {
  val pageInset = 16.dp
  val groupGap = 12.dp
  val cardRadius = 22.dp
  val minTouch = 48.dp
  val minRow = 68.dp
  val listIcon = 48.dp
  val detailIcon = 76.dp
}

internal val LocalAppearance = staticCompositionLocalOf<AppearanceSettings> {
  error("Missing LibCheckerTheme")
}

/** Bind once per Fragment view. The XML host and its siblings still need the original insets. */
internal fun ComposeView.setLibCheckerContent(
  repository: AppearanceSettingsRepository,
  content: @Composable () -> Unit
) {
  setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
  consumeWindowInsets = false
  val initial = repository.appearance
  setContent {
    val appearance by repository.appearanceValues.collectAsStateWithLifecycle(initial)
    LibCheckerTheme(appearance, content)
  }
}

@Composable
internal fun LibCheckerTheme(appearance: AppearanceSettings, content: @Composable () -> Unit) {
  val dark = when (NightModeResolver.resolve(appearance.darkMode)) {
    AppCompatDelegate.MODE_NIGHT_YES -> true
    AppCompatDelegate.MODE_NIGHT_NO -> false
    else -> isSystemInDarkTheme()
  }
  val controller = remember(dark, appearance.useMaterialColors) {
    ThemeController(
      colorSchemeMode = if (appearance.useMaterialColors && OsUtils.atLeastS()) ColorSchemeMode.MonetSystem else ColorSchemeMode.System,
      isDark = dark
    )
  }
  val palette = controller.currentColors()
  val colors = remember(palette, dark, appearance.isAmoledTheme) {
    when {
      !dark -> palette

      // Keep cards and dialogs elevated above the page, including in pure black mode.
      appearance.isAmoledTheme -> palette.copy(surface = Color.Black, background = Color.Black)

      // The non-Monet Miuix dark surface is already black. Reserve black for AMOLED.
      palette.surface == Color.Black -> palette.copy(surface = lerp(Color.Black, palette.surfaceContainer, 0.5f))

      else -> palette
    }
  }
  // App names, package identifiers and fallback strings can run opposite to the page direction.
  val base = MiuixTheme.textStyles
  val typography = remember(base) {
    base.copy(
      main = base.main.copy(textDirection = TextDirection.Content),
      body1 = base.body1.copy(textDirection = TextDirection.Content),
      body2 = base.body2.copy(textDirection = TextDirection.Content),
      title4 = base.title4.copy(textDirection = TextDirection.Content)
    )
  }
  CompositionLocalProvider(LocalAppearance provides appearance) {
    MiuixTheme(colors = colors, textStyles = typography, content = content)
  }
}
