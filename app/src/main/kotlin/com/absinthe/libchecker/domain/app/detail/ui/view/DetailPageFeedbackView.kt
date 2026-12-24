package com.absinthe.libchecker.domain.app.detail.ui.view

import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.components.EmptyState
import com.absinthe.libchecker.ui.components.LoadingState
import com.absinthe.libchecker.ui.theme.setLibCheckerContent

internal class DetailPageFeedbackView(context: Context, appearance: AppearanceSettingsRepository) : FrameLayout(context) {
  @get:StringRes var messageRes by mutableIntStateOf(R.string.loading)

  init {
    layoutParams = ViewGroup.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    addView(
      ComposeView(context).apply {
        setLibCheckerContent(appearance) {
          if (messageRes == R.string.loading) LoadingState() else EmptyState(message = stringResource(messageRes))
        }
      },
      LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    )
  }
}
