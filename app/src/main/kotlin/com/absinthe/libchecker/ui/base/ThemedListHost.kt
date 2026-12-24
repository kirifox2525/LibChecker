package com.absinthe.libchecker.ui.base

import android.view.Gravity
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
internal class ThemedListHost(
  private val content: View,
  appearance: AppearanceSettingsRepository,
  private val maxWidthDp: Int? = null,
  dialogs: @Composable () -> Unit = {}
) : FrameLayout(content.context) {
  var rowContext: CompositionContext? = null
    private set

  init {
    addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER_HORIZONTAL))
    val overlay = ComposeView(context)
    addView(overlay)
    overlay.setLibCheckerContent(appearance) {
      val parent = rememberCompositionContext()
      val surface = if (maxWidthDp == null) MiuixTheme.colorScheme.background else MiuixTheme.colorScheme.surface
      SideEffect {
        rowContext = parent
        setBackgroundColor(surface.toArgb())
      }
      dialogs()
    }
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    // Limit the distance between labels and controls on tablets, not the dialog overlay.
    maxWidthDp?.let {
      val maxWidth = (it * resources.displayMetrics.density).toInt()
      content.layoutParams.width = if (MeasureSpec.getSize(widthMeasureSpec) > maxWidth) maxWidth else LayoutParams.MATCH_PARENT
    }
    super.onMeasure(widthMeasureSpec, heightMeasureSpec)
  }
}
