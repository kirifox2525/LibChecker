package com.absinthe.libchecker.domain.settings.ui

import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.absinthe.libchecker.constant.Constants
import com.absinthe.libchecker.ui.preference.model.PreferenceItemRenderState
import com.absinthe.libchecker.ui.theme.LcSize
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsRow(
  title: String,
  state: PreferenceItemRenderState?,
  icon: Drawable?,
  entries: List<String>,
  selected: Int,
  threshold: Int,
  onThreshold: (Int) -> Unit,
  onSelect: (Int) -> Unit,
  onToggle: (Boolean) -> Unit,
  onClick: () -> Unit
) {
  val colors = MiuixTheme.colorScheme
  if (state == null) {
    SmallTitle(
      text = title,
      modifier = Modifier.semantics { heading() },
      textColor = colors.onSurfaceSecondary,
      insideMargin = PaddingValues(start = LcSize.pageInset, top = 16.dp, bottom = 8.dp)
    )
    return
  }
  key(state.preferenceKey) {
    val top = if (state.groupPosition.usesOuterTopCorners) LcSize.cardRadius else 0.dp
    val bottom = if (state.groupPosition.usesOuterBottomCorners) LcSize.cardRadius else 0.dp
    val modifier = Modifier
      .testTag(state.preferenceKey.orEmpty())
      .clip(RoundedCornerShape(top, top, bottom, bottom))
      .background(colors.surfaceContainer)
      .heightIn(min = 56.dp)
    val padding = PaddingValues(horizontal = LcSize.pageInset, vertical = 14.dp)
    val leading: @Composable () -> Unit = {
      AsyncImage(
        model = icon,
        contentDescription = null,
        modifier = Modifier.size(26.dp),
        colorFilter = ColorFilter.tint(colors.primary)
      )
    }
    val checked = state.toggleChecked
    when {
      checked != null -> SwitchPreference(
        checked = checked,
        onCheckedChange = onToggle,
        title = title,
        summary = state.summary,
        startAction = leading,
        insideMargin = padding,
        modifier = modifier.semantics { toggleableState = ToggleableState(checked) }
      )

      entries.isNotEmpty() -> WindowDropdownPreference(
        items = entries,
        selectedIndex = selected.coerceAtLeast(0),
        title = title,
        summary = state.summary ?: entries.getOrNull(selected),
        showValue = false,
        startAction = leading,
        insideMargin = padding,
        modifier = modifier,
        onSelectedIndexChange = onSelect
      )

      state.preferenceKey == Constants.PREF_LIB_REF_THRESHOLD -> {
        var value by remember(threshold) { mutableIntStateOf(threshold) }
        SliderPreference(
          value = value.toFloat(),
          valueRange = LIB_REFERENCE_THRESHOLD_MIN.toFloat()..LIB_REFERENCE_THRESHOLD_MAX.toFloat(),
          steps = LIB_REFERENCE_THRESHOLD_MAX - LIB_REFERENCE_THRESHOLD_MIN - 1,
          valueText = value.toString(),
          onValueChange = { value = it.roundToInt() },
          onValueChangeFinished = { onThreshold(value) },
          title = title,
          summary = state.summary,
          modifier = modifier,
          insideMargin = padding,
          startAction = leading
        )
      }

      state.showChevron -> ArrowPreference(
        title = title,
        summary = state.summary,
        modifier = modifier,
        startAction = leading,
        insideMargin = padding,
        onClick = onClick
      )

      else -> BasicComponent(
        title = title,
        summary = state.summary,
        modifier = modifier,
        startAction = leading,
        insideMargin = padding,
        onClick = onClick,
        endActions = {
          state.badgeDescription?.let { badge ->
            Box(Modifier.size(9.dp).background(colors.error, CircleShape).semantics { contentDescription = badge })
          }
        }
      )
    }
  }
}
