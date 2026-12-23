package com.absinthe.libchecker.ui.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.absinthe.libchecker.R
import com.absinthe.libchecker.ui.theme.LcSize
import com.absinthe.libchecker.ui.theme.LocalAppearance
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Group related controls, not individual items in a continuous app or library list. */
@Composable
internal fun LibCheckerGroup(
  modifier: Modifier = Modifier,
  title: String? = null,
  content: @Composable ColumnScope.() -> Unit
) {
  Column(modifier.padding(horizontal = LcSize.pageInset).padding(top = LcSize.groupGap)) {
    if (title != null) {
      SmallTitle(
        text = title,
        modifier = Modifier.semantics { heading() },
        insideMargin = PaddingValues(start = LcSize.pageInset, bottom = 8.dp),
        textColor = MiuixTheme.colorScheme.onSurfaceSecondary
      )
    }
    Card(modifier = Modifier.fillMaxWidth(), cornerRadius = LcSize.cardRadius, content = content)
  }
}

@Composable
internal fun LibCheckerListRow(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  summary: String? = null,
  leading: (@Composable () -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
  onLongClick: (() -> Unit)? = null,
  onLongClickLabel: String? = null
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = LcSize.minRow)
      .combinedClickable(
        role = Role.Button,
        onLongClickLabel = onLongClickLabel,
        onLongClick = onLongClick,
        onClick = onClick
      )
      .padding(horizontal = LcSize.pageInset, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(LcSize.groupGap)
  ) {
    leading?.invoke()
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MiuixTheme.textStyles.main,
        color = MiuixTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
      if (!summary.isNullOrBlank()) {
        Text(
          text = summary,
          style = MiuixTheme.textStyles.body2,
          color = MiuixTheme.colorScheme.onSurfaceSecondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
    trailing?.invoke()
  }
}

/** Use the app's Coil loader and prepared model. The adjacent label already names the app. */
@Composable
internal fun AppIcon(model: Any?, modifier: Modifier = Modifier, size: Dp = LcSize.listIcon) {
  val placeholder = painterResource(R.drawable.ic_icon_blueprint_background)
  AsyncImage(
    model = model,
    contentDescription = null,
    modifier = modifier.size(size),
    placeholder = placeholder,
    error = placeholder,
    fallback = placeholder
  )
}

@Composable
internal fun RuleIcon(painter: Painter, modifier: Modifier = Modifier, description: String? = null) {
  Icon(
    painter = painter,
    contentDescription = description,
    modifier = modifier.size(24.dp),
    tint = if (LocalAppearance.current.colorfulRuleIcon) Color.Unspecified else MiuixTheme.colorScheme.onSurface
  )
}
