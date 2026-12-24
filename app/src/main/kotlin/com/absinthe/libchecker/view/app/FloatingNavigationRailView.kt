package com.absinthe.libchecker.view.app

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import androidx.compose.ui.platform.ComposeView
import com.google.android.material.navigationrail.NavigationRailView

class FloatingNavigationRailView @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null
) : NavigationRailView(context, attrs),
  FloatingNavigationBar {
  private val thumbController = FloatingNavigationThumbController(
    host = this,
    vertical = true
  )

  internal var sidebar = false
    set(value) {
      if (field == value) return
      field = value
      if (value) thumbController.isFloating = false
      if (value) thumbController.setFloatingProgress(0f)
    }

  override var isFloating: Boolean
    get() = thumbController.isFloating
    set(value) {
      thumbController.isFloating = value
    }

  override val currentFloatingProgress: Float
    get() = thumbController.currentFloatingProgress

  override fun setFloatingProgress(progress: Float) = thumbController.setFloatingProgress(progress)

  override fun setBlurProgress(progress: Float) = thumbController.setBlurProgress(progress)

  override fun suppressDragUntilRelease() = thumbController.suppressDragUntilRelease()

  override fun setSelectedIndex(index: Int, animate: Boolean) = thumbController.setSelectedIndex(index, animate)

  override fun dispatchTouchEvent(event: MotionEvent): Boolean {
    thumbController.onDispatchTouchEvent(event)
    return super.dispatchTouchEvent(event)
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    if (sidebar) {
      val content = getChildAt(childCount - 1) as? ComposeView ?: return
      content.measure(MeasureSpec.makeMeasureSpec(measuredWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(measuredHeight, MeasureSpec.EXACTLY))
    } else {
      thumbController.onMeasure()
    }
  }

  override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
    super.onLayout(changed, left, top, right, bottom)
    if (sidebar) {
      (getChildAt(childCount - 1) as? ComposeView)?.layout(0, 0, width, height)
    } else {
      thumbController.onLayout()
    }
  }

  override fun onInterceptTouchEvent(event: MotionEvent): Boolean = thumbController.onInterceptTouchEvent(event) ?: super.onInterceptTouchEvent(event)

  override fun onTouchEvent(event: MotionEvent): Boolean = thumbController.onTouchEvent(event) ?: super.onTouchEvent(event)

  override fun onDetachedFromWindow() {
    thumbController.onDetachedFromWindow()
    super.onDetachedFromWindow()
  }
}
