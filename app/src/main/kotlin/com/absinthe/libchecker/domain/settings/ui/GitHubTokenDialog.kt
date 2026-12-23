package com.absinthe.libchecker.domain.settings.ui

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.absinthe.libchecker.R
import com.absinthe.libchecker.ui.theme.LcSize
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Keep the draft out of saved instance state, screen capture and ordinary settings state. */
@Suppress("DEPRECATION")
@Composable
internal fun GitHubTokenDialog(
  visible: Boolean,
  readToken: () -> String,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit
) {
  if (!visible) return
  var draft by remember { mutableStateOf(readToken()) }
  val window = LocalActivity.current?.window
  DisposableEffect(window) {
    val flag = WindowManager.LayoutParams.FLAG_SECURE
    val wasSecure = window?.attributes?.flags?.and(flag) == flag
    window?.addFlags(flag)
    onDispose {
      if (!wasSecure) window?.clearFlags(flag)
    }
  }

  OverlayDialog(
    show = true,
    title = stringResource(R.string.settings_github_token_dialog_title),
    summary = stringResource(R.string.settings_github_token_dialog_message),
    backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
    onDismissRequest = onDismiss
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      TextField(
        value = draft,
        onValueChange = { draft = it },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.settings_github_token_dialog_hint),
        keyboardOptions = KeyboardOptions(
          keyboardType = KeyboardType.Password,
          autoCorrectEnabled = false,
          imeAction = ImeAction.Done
        ),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation()
      )
      TextButton(
        text = stringResource(R.string.settings_github_token_clear),
        onClick = {
          onSave("")
          onDismiss()
        },
        modifier = Modifier.fillMaxWidth(),
        minHeight = LcSize.minTouch
      )
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(
          text = stringResource(android.R.string.cancel),
          onClick = onDismiss,
          modifier = Modifier.weight(1f),
          minHeight = LcSize.minTouch
        )
        TextButton(
          text = stringResource(android.R.string.ok),
          onClick = {
            onSave(draft.trim())
            onDismiss()
          },
          modifier = Modifier.weight(1f),
          minHeight = LcSize.minTouch,
          colors = ButtonDefaults.textButtonColorsPrimary()
        )
      }
    }
  }
}
