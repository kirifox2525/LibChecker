package com.absinthe.libchecker.view.app

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.absinthe.libchecker.utils.OsUtils
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlin.math.roundToInt

class FloatingBottomNavigationView @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null
) : BottomNavigationView(context, attrs),
  FloatingNavigationBar {
  internal var mini by mutableStateOf(false)
    private set
  var miniProgress: Float = 0f
    set(value) {
      if (field == value) return
      field = value
      mini = value > 0.5f
      requestLayout()
    }

  // Only the pre-Android 13 fallback needs the original gesture plumbing.
  private val fallbackDrag = if (OsUtils.atLeastT()) null else NavigationDragController(this, vertical = false)
  override var isFloating = false
  override var currentFloatingProgress = 0f
    private set

  override fun setFloatingProgress(progress: Float) {
    if (progress != currentFloatingProgress) {
      currentFloatingProgress = progress
      requestLayout()
    }
  }

  override fun suppressDragUntilRelease() {
    fallbackDrag?.suppress()
  }

  override fun dispatchTouchEvent(event: MotionEvent): Boolean {
    fallbackDrag?.onDown(event)
    return super.dispatchTouchEvent(event)
  }

  override fun onInterceptTouchEvent(event: MotionEvent): Boolean = (isFloating && fallbackDrag?.intercept(event) == true) || super.onInterceptTouchEvent(event)

  override fun onTouchEvent(event: MotionEvent): Boolean = (isFloating && fallbackDrag?.touch(event) == true) || super.onTouchEvent(event)

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    if (currentFloatingProgress == 1f) {
      val height = ((64 - 8 * miniProgress) * resources.displayMetrics.density).roundToInt() + paddingTop + paddingBottom
      super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(resolveSize(height, heightMeasureSpec), MeasureSpec.EXACTLY))
      return
    }
    super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    if (currentFloatingProgress > 0f) {
      val floatingHeight = (64 - 8 * miniProgress) * resources.displayMetrics.density + paddingTop + paddingBottom
      val height = (measuredHeight + (floatingHeight - measuredHeight) * currentFloatingProgress).roundToInt()
      val resolvedHeightSpec = MeasureSpec.makeMeasureSpec(
        resolveSize(height, heightMeasureSpec),
        MeasureSpec.EXACTLY
      )
      super.onMeasure(widthMeasureSpec, resolvedHeightSpec)
    }
  }
}
