package com.absinthe.libchecker.domain.home.ui.view

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.absinthe.libchecker.BuildConfig
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.home.model.HomeToolbarTitleState
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun HomeToolbarTitle(
  state: HomeToolbarTitleState,
  showBuildLabel: Boolean,
  modifier: Modifier = Modifier,
  large: Boolean = false
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Text(
      text = state.title.toString(),
      color = MiuixTheme.colorScheme.onSurface,
      style = if (large) MiuixTheme.textStyles.title1 else MiuixTheme.textStyles.title3,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false).testTag("home_title").semantics { heading() }
    )
    if (showBuildLabel && BuildConfig.IS_DEV_VERSION) {
      Image(
        painter = painterResource(R.drawable.ic_ci_label),
        contentDescription = null
      )
    }
    if (state.isLoading) {
      CircularProgressIndicator(modifier = Modifier.testTag("home_loading"), size = 18.dp, strokeWidth = 2.dp)
    }
  }
}
