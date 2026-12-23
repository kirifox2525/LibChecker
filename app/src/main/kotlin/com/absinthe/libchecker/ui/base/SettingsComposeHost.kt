package com.absinthe.libchecker.ui.base

import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** One lifecycle-bound theme and overlay above the existing scroll host. The pooled
 * ComposeViews inherit this context instead of registering a settings listener per row. */
internal class SettingsComposeHost(
  content: View,
  appearance: AppearanceSettingsRepository,
  dialogs: @Composable () -> Unit
) : FrameLayout(content.context) {
  var rowContext: CompositionContext? = null
    private set

  init {
    addView(content)
    val overlay = ComposeView(context)
    addView(overlay)
    overlay.setLibCheckerContent(appearance) {
      val parent = rememberCompositionContext()
      val surface = MiuixTheme.colorScheme.surface
      SideEffect {
        rowContext = parent
        setBackgroundColor(surface.toArgb())
      }
      dialogs()
    }
  }
}
