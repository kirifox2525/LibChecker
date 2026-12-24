package com.absinthe.libchecker.view.app

import android.graphics.Rect
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.google.android.material.navigation.NavigationBarView
import kotlin.math.abs

interface FloatingNavigationBar {
  var isFloating: Boolean
  val currentFloatingProgress: Float
  fun setFloatingProgress(progress: Float)
  fun suppressDragUntilRelease()
}

/** Input only. Miuix owns all visible selection and press feedback. */
internal class NavigationDragController(private val host: NavigationBarView, private val vertical: Boolean) {
  private val touchSlop = ViewConfiguration.get(host.context).scaledTouchSlop
  private val bounds = Rect()
  private var startX = 0f
  private var startY = 0f
  private var suppressed = false
  private var dragging = false

  fun onDown(event: MotionEvent) {
    if (event.actionMasked != MotionEvent.ACTION_DOWN) return
    startX = event.x
    startY = event.y
    suppressed = false
    dragging = false
  }

  fun suppress() {
    suppressed = true
    dragging = false
    host.parent?.requestDisallowInterceptTouchEvent(false)
  }

  fun intercept(event: MotionEvent): Boolean {
    if (suppressed || event.actionMasked != MotionEvent.ACTION_MOVE) return false
    val dx = abs(event.x - startX)
    val dy = abs(event.y - startY)
    val along = if (vertical) dy else dx
    val across = if (vertical) dx else dy
    if (along <= touchSlop || along <= across) return false
    dragging = true
    host.parent?.requestDisallowInterceptTouchEvent(true)
    return true
  }

  fun touch(event: MotionEvent): Boolean {
    if (!dragging || suppressed) return false
    when (event.actionMasked) {
      MotionEvent.ACTION_UP -> {
        if (event.x < 0f || event.x >= host.width || event.y < 0f || event.y >= host.height) {
          suppress()
          return true
        }
        for (index in 0 until host.menu.size()) {
          val id = host.menu.getItem(index).itemId
          val item = host.findViewById<View>(id) ?: continue
          bounds.set(0, 0, item.width, item.height)
          host.offsetDescendantRectToMyCoords(item, bounds)
          val reached = if (vertical) event.y >= bounds.top && event.y < bounds.bottom else event.x >= bounds.left && event.x < bounds.right
          if (reached) {
            if (host.selectedItemId != id) {
              host.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
              host.selectedItemId = id
            }
            break
          }
        }
        suppress()
      }

      MotionEvent.ACTION_CANCEL -> suppress()
    }
    return true
  }
}
