package com.absinthe.libchecker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.absinthe.libchecker.ui.theme.LcSize
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Keep mounted while hidden for the exit animation. The caller closes on either event. */
@Composable
internal fun ConfirmationDialog(
  visible: Boolean,
  title: String,
  message: String,
  confirmLabel: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
  destructive: Boolean = false
) {
  OverlayDialog(
    show = visible,
    onDismissRequest = onDismiss,
    backgroundColor = MiuixTheme.colorScheme.surfaceContainer
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).semantics { paneTitle = title },
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(LcSize.groupGap)
    ) {
      Text(
        text = title,
        modifier = Modifier.semantics { heading() },
        style = MiuixTheme.textStyles.title4,
        color = MiuixTheme.colorScheme.onSurfaceContainer,
        textAlign = TextAlign.Center
      )
      Text(
        text = message,
        style = MiuixTheme.textStyles.body1,
        color = MiuixTheme.colorScheme.onSurfaceSecondary,
        textAlign = TextAlign.Center
      )
      Row(horizontalArrangement = Arrangement.spacedBy(LcSize.groupGap)) {
        TextButton(
          text = stringResource(android.R.string.cancel),
          modifier = Modifier.weight(1f),
          minHeight = LcSize.minTouch,
          onClick = onDismiss
        )
        TextButton(
          text = confirmLabel,
          modifier = Modifier.weight(1f),
          minHeight = LcSize.minTouch,
          colors = if (destructive) {
            ButtonDefaults.textButtonColors(
              color = MiuixTheme.colorScheme.error,
              textColor = MiuixTheme.colorScheme.onError
            )
          } else {
            ButtonDefaults.textButtonColorsPrimary()
          },
          onClick = onConfirm
        )
      }
    }
  }
}
