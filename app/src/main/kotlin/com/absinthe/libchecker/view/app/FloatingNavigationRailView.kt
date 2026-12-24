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
  private val drag = NavigationDragController(this, vertical = true)
  internal var sidebar = false
  override var isFloating = false
  override var currentFloatingProgress = 0f
    private set

  override fun setFloatingProgress(progress: Float) {
    currentFloatingProgress = progress
  }

  override fun suppressDragUntilRelease() = drag.suppress()

  override fun dispatchTouchEvent(event: MotionEvent): Boolean {
    drag.onDown(event)
    return super.dispatchTouchEvent(event)
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    if (sidebar) {
      val content = getChildAt(childCount - 1) as? ComposeView ?: return
      content.measure(MeasureSpec.makeMeasureSpec(measuredWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(measuredHeight, MeasureSpec.EXACTLY))
    }
  }

  override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
    super.onLayout(changed, left, top, right, bottom)
    if (sidebar) {
      (getChildAt(childCount - 1) as? ComposeView)?.layout(0, 0, width, height)
    }
  }

  override fun onInterceptTouchEvent(event: MotionEvent): Boolean = (isFloating && !sidebar && drag.intercept(event)) || super.onInterceptTouchEvent(event)

  override fun onTouchEvent(event: MotionEvent): Boolean = (isFloating && !sidebar && drag.touch(event)) || super.onTouchEvent(event)
}
