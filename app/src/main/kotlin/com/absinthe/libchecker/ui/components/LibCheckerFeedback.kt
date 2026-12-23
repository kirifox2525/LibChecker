package com.absinthe.libchecker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.absinthe.libchecker.R
import com.absinthe.libchecker.ui.theme.LcSize
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun LoadingState(modifier: Modifier = Modifier, message: String = stringResource(R.string.loading)) {
  PageFeedback(message, modifier) {
    CircularProgressIndicator()
  }
}

@Composable
internal fun EmptyState(modifier: Modifier = Modifier, message: String = stringResource(R.string.empty_list)) {
  PageFeedback(message, modifier) {
    Icon(
      painter = rememberSymbolPainter(MiuixIcons.Symbol.Folder),
      contentDescription = null,
      modifier = Modifier.size(LcSize.listIcon),
      tint = MiuixTheme.colorScheme.onSurfaceVariantSummary
    )
  }
}

@Composable
internal fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
  PageFeedback(message, modifier, onRetry) {
    Icon(
      painter = rememberSymbolPainter(MiuixIcons.Symbol.Error1),
      contentDescription = null,
      modifier = Modifier.size(LcSize.listIcon),
      tint = MiuixTheme.colorScheme.error
    )
  }
}

@Composable
private fun PageFeedback(
  message: String,
  modifier: Modifier,
  onRetry: (() -> Unit)? = null,
  icon: @Composable () -> Unit
) {
  Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Column(
      modifier = Modifier.verticalScroll(rememberScrollState()).padding(LcSize.pageInset),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(LcSize.groupGap)
    ) {
      icon()
      Text(
        text = message,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MiuixTheme.textStyles.body1,
        color = MiuixTheme.colorScheme.onSurfaceSecondary,
        textAlign = TextAlign.Center
      )
      if (onRetry != null) {
        TextButton(
          text = stringResource(R.string.action_retry),
          onClick = onRetry,
          minHeight = LcSize.minTouch,
          colors = ButtonDefaults.textButtonColorsPrimary()
        )
      }
    }
  }
}
