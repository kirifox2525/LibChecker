package com.absinthe.libchecker.domain.about.ui

import android.text.method.LinkMovementMethod
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.absinthe.libchecker.BuildConfig
import com.absinthe.libchecker.R
import com.absinthe.libchecker.ui.components.AppIcon
import com.absinthe.libchecker.ui.theme.LcSize
import com.mikepenz.aboutlibraries.entity.Library
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
internal fun AboutHeader(
  loading: Boolean,
  empty: Boolean,
  developers: () -> Unit,
  contributors: () -> Unit,
  credits: () -> Unit
) {
  val colors = MiuixTheme.colorScheme
  Column(
    Modifier.fillMaxWidth().padding(top = 20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    AppIcon(R.mipmap.ic_launcher, size = LcSize.detailIcon)
    Text(stringResource(R.string.app_name), style = MiuixTheme.textStyles.title2)
    Text(
      stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
      modifier = Modifier.testTag("about_version"),
      color = colors.onSurfaceSecondary
    )
    Text(
      stringResource(R.string.about_info),
      modifier = Modifier.padding(horizontal = LcSize.pageInset, vertical = 8.dp),
      textAlign = TextAlign.Center,
      color = colors.onSurfaceSecondary
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      TextButton(text = stringResource(R.string.about_devs), onClick = developers)
      TextButton(text = stringResource(R.string.about_contribs), onClick = contributors)
      TextButton(text = stringResource(R.string.about_credits), onClick = credits)
    }
    SmallTitle(
      text = stringResource(R.string.about_libraries),
      modifier = Modifier.fillMaxWidth(),
      insideMargin = PaddingValues(start = LcSize.pageInset, top = 12.dp)
    )
    if (empty) {
      Text(stringResource(if (loading) R.string.loading else R.string.about_libraries_unavailable))
    }
  }
}

@Composable
internal fun LibraryRow(library: Library, first: Boolean, last: Boolean, onClick: () -> Unit) {
  val colors = MiuixTheme.colorScheme
  val top = if (first) LcSize.cardRadius else 0.dp
  val bottom = if (last) LcSize.cardRadius else 0.dp
  val authors = library.developers.mapNotNull { it.name }.filter(String::isNotBlank)
    .joinToString(", ").ifBlank { library.organization?.name.orEmpty() }
  val metadata = listOfNotNull(library.artifactVersion, authors).filter(String::isNotBlank).joinToString(" · ")
  val licenses = library.licenses.map { it.spdxId?.takeIf(String::isNotBlank) ?: it.name }
    .filter(String::isNotBlank).distinct()
  Column(
    Modifier.fillMaxWidth().testTag(library.uniqueId)
      .clip(RoundedCornerShape(top, top, bottom, bottom))
      .background(colors.surfaceContainer)
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = LcSize.pageInset, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Text(library.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (metadata.isNotBlank()) {
      Text(metadata, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, color = colors.onSurfaceSecondary)
    }
    if (licenses.isNotEmpty()) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        licenses.forEach { label ->
          Text(
            label,
            modifier = Modifier.background(colors.primary.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
              .padding(horizontal = 8.dp, vertical = 2.dp),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = colors.primary
          )
        }
      }
    }
  }
}

@Composable
internal fun AboutMessageDialog(message: AboutMessage, openWebsite: (String) -> Unit, dismiss: () -> Unit) {
  WindowDialog(show = true, title = message.title, onDismissRequest = dismiss) {
    val colors = MiuixTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
      // Keep the original Spanned text and clickable URLSpan ranges, including offline licenses.
      AndroidView(
        factory = {
          TextView(it).apply {
            id = android.R.id.message
            movementMethod = LinkMovementMethod.getInstance()
          }
        },
        update = {
          it.setTextColor(colors.onSurface.toArgb())
          it.setLinkTextColor(colors.primary.toArgb())
          it.text = message.body
        },
        modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())
      )
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        message.website?.let { url ->
          TextButton(text = stringResource(R.string.about_website), modifier = Modifier.weight(1f), onClick = { openWebsite(url) })
        }
        TextButton(text = stringResource(android.R.string.ok), modifier = Modifier.weight(1f), onClick = dismiss)
      }
    }
  }
}
