package com.absinthe.libchecker.domain.app.detail.ui.view

import android.content.Context
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.app.detail.model.DetailInfoItemDisplay
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.adapter.BindOnlyAdapter
import com.absinthe.libchecker.ui.app.BottomSheetRecyclerView
import com.absinthe.libchecker.ui.components.AppIcon
import com.absinthe.libchecker.ui.theme.LcSize
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import com.absinthe.libchecker.utils.extensions.copyToClipboard
import com.absinthe.libchecker.utils.extensions.dp as px
import com.absinthe.libchecker.utils.extensions.openUrlInBrowser
import com.absinthe.libchecker.view.app.BottomSheetScaffoldView
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class DetailFact(
  val title: String,
  val value: String,
  val icon: Int? = null,
  val link: String? = null,
  val copyValue: String? = null,
  val copyBlock: String? = null
)

internal fun DetailInfoItemDisplay.toFact(context: Context) = DetailFact(
  title = context.getString(tipRes),
  value = text.toString(),
  icon = iconRes,
  link = linkUrl
)

/** Keep the existing draggable sheet and nested scrolling, including repeated expansion. */
class DetailFactsSheet(
  context: Context,
  appearance: AppearanceSettingsRepository,
  titleRes: Int
) : BottomSheetScaffoldView(context) {
  private var title by mutableStateOf("")
  private var subtitle by mutableStateOf<String?>(null)
  private var icon by mutableStateOf<Any?>(null)
  private val fields = BindOnlyAdapter({ DetailFactView(it, appearance) }, DetailFactView::bind)

  init {
    header.title.setText(titleRes)
    setPaddingRelative(16.px, 12.px, 16.px, 0)
    addContentView(
      ComposeView(context).apply {
        setLibCheckerContent(appearance) {
          if (title.isNotEmpty() || icon != null) DetailSheetIdentity(title, subtitle, icon)
        }
      }
    )
    val list = BottomSheetRecyclerView(context).apply {
      configureVerticalList()
      layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
      adapter = fields
      itemAnimator = null
      setPaddingRelative(0, 0, 0, 12.px)
    }
    addFullWidthList(list)
  }

  internal fun bind(title: String, icon: Any?, facts: List<DetailFact>, subtitle: String? = null) {
    this.title = title
    this.icon = icon
    this.subtitle = subtitle
    fields.setList(facts)
  }
}

internal class DetailFactView(context: Context, appearance: AppearanceSettingsRepository) : FrameLayout(context) {

  private var field by mutableStateOf<DetailFact?>(null)

  init {
    addView(
      ComposeView(context).apply {
        setLibCheckerContent(appearance) { field?.let { DetailFactRow(it) } }
      }
    )
  }

  fun bind(fact: DetailFact) {
    field = fact
  }
}

@Composable
internal fun DetailSheetIdentity(title: String, subtitle: String?, icon: Any?) {
  Column(
    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp).testTag("detail_sheet_identity"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    AppIcon(icon, size = LcSize.listIcon)
    if (title.isNotEmpty()) {
      Text(
        title,
        Modifier.semantics { heading() },
        color = MiuixTheme.colorScheme.onSurface,
        style = MiuixTheme.textStyles.title3,
        textAlign = TextAlign.Center
      )
    }
    subtitle?.let { Text(it, color = MiuixTheme.colorScheme.onSurfaceSecondary, style = MiuixTheme.textStyles.body2, textAlign = TextAlign.Center) }
  }
}

@Composable
private fun DetailFactRow(fact: DetailFact) {
  val context = LocalContext.current
  val colors = MiuixTheme.colorScheme
  val longCopy = fact.copyBlock
  val copy = stringResource(android.R.string.copy)
  val actions = if (fact.link != null) {
    Modifier.clickable(role = Role.Button) { context.openUrlInBrowser(fact.link) }
  } else if (longCopy != null) {
    Modifier.pointerInput(longCopy) { detectTapGestures(onLongPress = { context.copyToClipboard(longCopy) }) }
      .semantics {
        onLongClick(copy) {
          context.copyToClipboard(longCopy)
          true
        }
      }
  } else {
    Modifier
  }
  Box(Modifier.fillMaxWidth().padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
    Row(
      Modifier.widthIn(max = 800.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(colors.onSurface.copy(alpha = 0.05f)).then(actions).padding(12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      fact.icon?.let { Icon(painterResource(it), null, Modifier.size(20.dp), tint = colors.onSurfaceSecondary) }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(fact.title, color = colors.onSurfaceSecondary, style = MiuixTheme.textStyles.body2)
        val value: @Composable () -> Unit = {
          Text(fact.value, color = if (fact.link == null) colors.onSurface else colors.primary, style = MiuixTheme.textStyles.body1)
        }
        if (fact.link != null || longCopy != null) value() else SelectionContainer { value() }
      }
      fact.copyValue?.let { value ->
        IconButton(onClick = { context.copyToClipboard(value) }, minWidth = LcSize.minTouch, minHeight = LcSize.minTouch) {
          Icon(painterResource(R.drawable.ic_content_copy), copy, Modifier.size(20.dp), tint = colors.onSurface)
        }
      }
    }
  }
}
