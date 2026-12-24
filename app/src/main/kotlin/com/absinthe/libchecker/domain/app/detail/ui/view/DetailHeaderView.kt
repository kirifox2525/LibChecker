package com.absinthe.libchecker.domain.app.detail.ui.view

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.appcompat.widget.AppCompatImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.app.detail.header.AppDetailHeaderTitleData
import com.absinthe.libchecker.domain.app.detail.header.DetailHeaderExtraInfoState
import com.absinthe.libchecker.domain.app.detail.header.DetailHeaderRenderState
import com.absinthe.libchecker.domain.app.detail.ui.adapter.node.AbiLabelNode
import com.absinthe.libchecker.domain.app.detail.ui.setDetailIconLongClick
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.theme.LcSize
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import com.absinthe.libchecker.utils.extensions.copyToClipboard
import com.absinthe.libraries.utils.utils.AntiShakeUtils
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

class DetailHeaderView(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
  internal data class Identity(
    val header: DetailHeaderRenderState,
    val bitmap: Bitmap?,
    val loadIconForInspector: () -> Drawable?
  )

  internal var identity by mutableStateOf<Identity?>(null)
  private var abis by mutableStateOf(emptyList<AbiLabelNode>())
  private var tintedAbis by mutableStateOf(false)

  internal fun setAbiLabels(abis: List<AbiLabelNode>, tint: Boolean) {
    this.abis = abis
    tintedAbis = tint
  }

  internal fun install(
    appearance: AppearanceSettingsRepository,
    blurView: View,
    onAppInfo: (String) -> Unit,
    onBundle: () -> Unit
  ) {
    addView(
      ComposeView(context).apply {
        setLibCheckerContent(appearance) {
          val data = identity ?: return@setLibCheckerContent
          key(data.header.renderId) {
            DetailHeaderCard(data, abis, tintedAbis, blurView, onAppInfo, onBundle)
          }
        }
      }
    )
  }
}

@Composable
private fun DetailHeaderCard(
  identity: DetailHeaderView.Identity,
  abis: List<AbiLabelNode>,
  tintedAbis: Boolean,
  blurView: View,
  onAppInfo: (String) -> Unit,
  onBundle: () -> Unit
) {
  val colors = MiuixTheme.colorScheme
  Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    BoxWithConstraints(
      Modifier.widthIn(max = DetailMaxWidth).fillMaxWidth()
        .clip(RoundedCornerShape(LcSize.cardRadius))
        .background(colors.onSurface.copy(alpha = 0.035f))
        .padding(LcSize.pageInset)
    ) {
      val metadata: @Composable () -> Unit = {
        HeaderAttributes(identity.header.extraInfo, onBundle)
        if (abis.isNotEmpty()) AbiBadges(abis, tintedAbis)
      }
      if (maxWidth >= 568.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.weight(1f)) { HeaderIdentity(identity, blurView, onAppInfo) }
          Column(
            Modifier.weight(1f).testTag("detail_header_wide_attributes"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) { metadata() }
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HeaderIdentity(identity, blurView, onAppInfo)
          metadata()
        }
      }
    }
  }
}

@Composable
private fun HeaderIdentity(identity: DetailHeaderView.Identity, blurView: View, onAppInfo: (String) -> Unit) {
  val (state, bitmap, loadIcon) = identity
  val title: AppDetailHeaderTitleData = state.title
  val name = title.appName?.takeIf(String::isNotBlank)
  val colors = MiuixTheme.colorScheme
  Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
    // The long-press icon inspector uses the live ImageView for its layer/blur overlay.
    AndroidView(
      factory = { context ->
        AppCompatImageView(context).apply {
          scaleType = ImageView.ScaleType.FIT_CENTER
          setDetailIconLongClick(blurView, loadIcon)
        }
      },
      update = { image ->
        if (bitmap == null) image.setImageResource(R.drawable.ic_icon_blueprint) else image.setImageBitmap(bitmap)
        image.contentDescription = title.title
        image.setOnClickListener(
          if (title.isAppInfoAvailable) {
            View.OnClickListener {
              if (!AntiShakeUtils.isInvalidClick(it)) onAppInfo(title.packageName)
            }
          } else {
            null
          }
        )
      },
      modifier = Modifier.size(LcSize.detailIcon)
    )
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      val heading = name ?: title.packageName.ifBlank { title.title }
      Text(
        heading,
        Modifier.testTag("detail_app_name").copyOnHold(heading).semantics { heading() },
        color = colors.onSurface,
        style = MiuixTheme.textStyles.title2,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
      if (name != null && title.packageName.isNotBlank()) {
        Text(
          title.packageName,
          Modifier.testTag("detail_package_name").copyOnHold(title.packageName),
          color = colors.onSurfaceSecondary,
          style = MiuixTheme.textStyles.body2,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
      Text(title.versionInfo, Modifier.copyOnHold(title.versionInfo), color = colors.onSurfaceSecondary, style = MiuixTheme.textStyles.body2)
    }
  }
}

@Composable
private fun HeaderAttributes(extra: DetailHeaderExtraInfoState, onBundle: () -> Unit) {
  when (extra) {
    DetailHeaderExtraInfoState.Loading -> CircularProgressIndicator(modifier = Modifier.size(20.dp))

    DetailHeaderExtraInfoState.Empty -> Unit

    is DetailHeaderExtraInfoState.Android -> {
      val data = extra.value
      val labels = listOf(
        stringResource(R.string.detail_target_sdk) to data.targetSdkInfo,
        stringResource(R.string.detail_min_sdk) to data.minSdkInfo,
        stringResource(R.string.detail_compile_sdk) to data.compileSdkInfo,
        stringResource(R.string.detail_package_size) to if (data.hasSplits) "∑ ${data.sizeInfo}" else data.sizeInfo
      )
      val copyText = buildString {
        data.sharedUserId?.let { append("sharedUserId = ").appendLine(it) }
        append(labels.joinToString(" ") { (label, value) -> "$label: $value" })
      }
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { index, (label, value) ->
          HeaderMetric(label, value, copyText, if (index == labels.lastIndex && data.hasSplits) onBundle else null)
        }
      }
      data.sharedUserId?.let {
        Text(
          "sharedUserId = $it",
          Modifier.copyOnHold(copyText),
          color = MiuixTheme.colorScheme.onSurfaceSecondary,
          style = MiuixTheme.textStyles.body2
        )
      }
    }

    is DetailHeaderExtraInfoState.Harmony -> {
      val target = stringResource(R.string.detail_target_sdk)
      val min = stringResource(R.string.detail_min_sdk)
      val copyText = buildString {
        extra.jointUserId?.let { append("jointUserId = ").appendLine(it) }
        append("$target: ${extra.targetVersion} $min: ${extra.minSdkVersion}")
      }
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HeaderMetric(target, extra.targetVersion, copyText)
        HeaderMetric(min, extra.minSdkVersion, copyText)
      }
      extra.jointUserId?.let {
        Text(
          "jointUserId = $it",
          Modifier.copyOnHold(copyText),
          color = MiuixTheme.colorScheme.onSurfaceSecondary,
          style = MiuixTheme.textStyles.body2
        )
      }
    }
  }
}

@Composable
private fun HeaderMetric(label: String, value: String, copyText: String, onClick: (() -> Unit)? = null) {
  val colors = MiuixTheme.colorScheme
  val context = LocalContext.current
  val text = "$label: $value"
  val action = if (onClick == null) {
    Modifier.copyOnHold(text)
  } else {
    Modifier.testTag("detail_bundle").combinedClickable(role = Role.Button, onLongClick = { context.copyToClipboard(copyText) }, onClick = onClick)
  }
  Row(
    Modifier.clip(RoundedCornerShape(12.dp)).background(colors.surface).then(action)
      .heightIn(min = if (onClick != null) 48.dp else 32.dp).padding(horizontal = 10.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(text, color = if (onClick == null) colors.onSurface else colors.primary, style = MiuixTheme.textStyles.body2)
    if (onClick != null) {
      Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(16.dp), tint = colors.primary)
    }
  }
}

@Composable
private fun AbiBadges(abis: List<AbiLabelNode>, tint: Boolean) {
  val colors = MiuixTheme.colorScheme
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    abis.forEach { abi ->
      val color = if (!tint) {
        colors.onSurfaceSecondary
      } else if (abi.is64Bit) {
        colors.primary
      } else {
        colors.secondary
      }
      val badge: @Composable () -> Unit = {
        Icon(
          painterResource(detailAbiIcon(abi.abi)),
          abi.contentDescription,
          Modifier.size(42.dp, 28.dp),
          tint = color.copy(alpha = if (abi.active) 1f else 0.55f)
        )
      }
      val action = abi.action
      if (action == null) {
        badge()
      } else {
        IconButton(action, minWidth = LcSize.minTouch, minHeight = LcSize.minTouch, content = badge)
      }
    }
  }
}

@Composable
private fun Modifier.copyOnHold(text: String): Modifier {
  val context = LocalContext.current
  val copy = stringResource(android.R.string.copy)
  return pointerInput(text) {
    detectTapGestures(onLongPress = { context.copyToClipboard(text) })
  }.semantics {
    onLongClick(copy) {
      context.copyToClipboard(text)
      true
    }
  }
}
