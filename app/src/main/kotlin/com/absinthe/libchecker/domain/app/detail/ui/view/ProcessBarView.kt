package com.absinthe.libchecker.domain.app.detail.ui.view

import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp as composeDp
import androidx.core.view.isGone
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.absinthe.libchecker.domain.app.detail.model.ProcessBarAction
import com.absinthe.libchecker.domain.app.detail.model.ProcessBarItemRenderState
import com.absinthe.libchecker.domain.app.detail.model.ProcessBarRenderState
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.adapter.BindOnlyAdapter
import com.absinthe.libchecker.ui.theme.LcSize
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import com.absinthe.libchecker.utils.extensions.dp
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

class ProcessBarView(context: Context, appearance: AppearanceSettingsRepository) : RecyclerView(context) {

  private val processBarAdapter = BindOnlyAdapter({ ProcessBarItemView(it, appearance) }, ProcessBarItemView::bind)
  private var onAction: (ProcessBarAction) -> Unit = {}

  init {
    isHorizontalScrollBarEnabled = false
    layoutManager = LinearLayoutManager(context, HORIZONTAL, false)
    adapter = processBarAdapter
    setPaddingRelative(16.dp, 0, 16.dp, 4.dp)
    clipToPadding = false
    clipChildren = false
    itemAnimator = null
    processBarAdapter.setOnItemClickListener { _, _, position ->
      val item = processBarAdapter.getItem(position)
      onAction(ProcessBarAction.ProcessSelectionChanged(item.process.takeUnless { item.selected }))
    }
  }

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    val maxContentWidth = (DetailMaxWidth.value * resources.displayMetrics.density).toInt()
    val side = ((w - maxContentWidth) / 2).coerceAtLeast(0) + 16.dp
    setPaddingRelative(side, 0, side, 4.dp)
  }

  fun bind(state: ProcessBarRenderState, onAction: (ProcessBarAction) -> Unit) {
    this.onAction = onAction
    isGone = !state.visible
    processBarAdapter.setList(state.items)
  }

  private class ProcessBarItemView(context: Context, appearance: AppearanceSettingsRepository) : FrameLayout(context) {
    private var item by mutableStateOf<ProcessBarItemRenderState?>(null)

    init {
      layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
      importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
      addView(
        ComposeView(context).apply {
          setLibCheckerContent(appearance) {
            val data = item ?: return@setLibCheckerContent
            val colors = MiuixTheme.colorScheme
            Button(
              onClick = { this@ProcessBarItemView.performClick() },
              modifier = Modifier.padding(end = 6.composeDp).semantics { selected = data.selected },
              minWidth = 0.composeDp,
              minHeight = LcSize.minTouch,
              cornerRadius = 24.composeDp,
              insideMargin = PaddingValues(horizontal = 12.composeDp),
              colors = ButtonDefaults.buttonColors(
                color = if (data.selected) colors.primaryContainer else colors.secondaryVariant,
                contentColor = if (data.selected) colors.primary else colors.onSurface
              )
            ) {
              Badge(containerColor = Color(data.color))
              Spacer(Modifier.width(8.composeDp))
              Text(data.process, style = MiuixTheme.textStyles.body2)
            }
          }
        }
      )
    }

    fun bind(data: ProcessBarItemRenderState) {
      item = data
      contentDescription = data.process
      isSelected = data.selected
    }
  }
}
