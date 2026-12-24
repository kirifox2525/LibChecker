package com.absinthe.libchecker.domain.app.detail.ui.view

import android.content.Intent
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.appcompat.view.ContextThemeWrapper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.absinthe.libchecker.R
import com.absinthe.libchecker.constant.Constants
import com.absinthe.libchecker.domain.app.detail.header.AppDetailHeaderExtraInfo
import com.absinthe.libchecker.domain.app.detail.header.AppDetailHeaderTitleData
import com.absinthe.libchecker.domain.app.detail.header.DetailHeaderExtraInfoState
import com.absinthe.libchecker.domain.app.detail.header.DetailHeaderRenderState
import com.absinthe.libchecker.domain.app.detail.ui.DetailHeaderBinder
import com.absinthe.libchecker.domain.app.detail.ui.adapter.node.AbiLabelNode
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.domain.snapshot.track.ui.TrackActivity
import com.absinthe.libchecker.view.CollapsedToolbarView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class DetailsTitleAccessibilityInstrumentedTest {
  @get:Rule val compose = createEmptyComposeRule()

  @Test
  fun onlyTheSplitSizeOpensTheSheetEvenAfterRebinding() {
    ActivityScenario.launch(TrackActivity::class.java).use { scenario ->
      lateinit var title: DetailHeaderView
      lateinit var binder: DetailHeaderBinder
      var opened = 0
      val appearance = GlobalContext.get().get<AppearanceSettingsRepository>()
      scenario.onActivity { activity ->
        title = DetailHeaderView(activity)
        activity.setContentView(title)
        binder = DetailHeaderBinder(title, CollapsedToolbarView(activity), title, appearance, {}, { opened++ })
      }
      val info = AppDetailHeaderExtraInfo("37", "32", "37", "125 MB", hasSplits = true, sharedUserId = "com.example")
      val state = DetailHeaderRenderState(
        renderId = 0,
        title = AppDetailHeaderTitleData("com.example", "Example", "Example", "1.0", false),
        extraInfo = DetailHeaderExtraInfoState.Android(info)
      )
      for (direction in listOf(View.LAYOUT_DIRECTION_LTR, View.LAYOUT_DIRECTION_RTL)) {
        compose.runOnIdle {
          title.layoutDirection = direction
          binder.bind(state, null)
        }
        val before = compose.runOnIdle { opened }
        compose.onNodeWithText("Target: 37").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("sharedUserId = com.example").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithTag("detail_bundle").assertIsDisplayed().performClick().performSemanticsAction(SemanticsActions.OnLongClick)
        compose.runOnIdle { assertEquals(before + 1, opened) }
        compose.runOnIdle { binder.bind(state.copy(extraInfo = DetailHeaderExtraInfoState.Android(info.copy(hasSplits = false))), null) }
        compose.onNodeWithTag("detail_bundle").assertDoesNotExist()
        compose.onNodeWithText("Size: 125 MB").assertIsDisplayed().assertHasNoClickAction()
      }
      compose.runOnIdle { binder.bind(state.copy(extraInfo = DetailHeaderExtraInfoState.Harmony("12", "10", "com.example")), null) }
      compose.onNodeWithText("Target: 12").assertIsDisplayed()
      compose.onNodeWithText("Min: 10").assertIsDisplayed()
      compose.onNodeWithText("jointUserId = com.example").assertIsDisplayed()
    }
  }

  @Test
  fun badgesAreSeparateSpeakingNodesWithScreenBoundsInBothDirections() {
    withAttachedContainer { parent ->
      val context = ContextThemeWrapper(parent.context, R.style.AppTheme)
      val abis = listOf(
        Constants.ARMV8, Constants.ARMV7, Constants.ARMV5, Constants.X86_64,
        Constants.X86, Constants.MIPS64, Constants.MIPS, Constants.RISCV64,
        Constants.RISCV32, Constants.MULTI_ARCH
      )
      for (direction in listOf(View.LAYOUT_DIRECTION_LTR, View.LAYOUT_DIRECTION_RTL)) {
        for (tinted in listOf(false, true)) {
          var clicks = 0
          val title = DetailsTitleView(context).apply {
            layoutDirection = direction
            appNameView.text = "Example"
            packageNameView.text = "com.example"
            versionInfoView.text = "1.0"
            extraInfoView.text = "Size: 10 MB"
            setAbiLabels(
              abis.mapIndexed { index, abi ->
                AbiLabelNode(
                  abi = abi,
                  active = index % 2 == 0,
                  contentDescription = "ABI $abi",
                  is64Bit = index % 2 == 0,
                  action = if (abi == Constants.MULTI_ARCH) ({ clicks++ }) else null
                )
              },
              tintAbiLabels = tinted
            )
          }
          parent.addView(title)
          val badges = title.getChildAt(title.childCount - 1) as ViewGroup
          assertTrue(title.isAttachedToWindow)
          assertTrue(badges.getChildAt(0).isAttachedToWindow)
          // Exercise wrapping as well as the ordinary single-badge case below.
          val width = (240 * context.resources.displayMetrics.density).toInt()
          title.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), 0)
          title.layout(0, 0, title.measuredWidth, title.measuredHeight)
          assertTrue(badges.top >= title.extraInfoView.bottom)
          val firstBadge = badges.getChildAt(0)
          assertTrue(badges.getChildAt(abis.lastIndex).top >= firstBadge.bottom)
          if (direction == View.LAYOUT_DIRECTION_RTL) {
            assertEquals(title.appNameView.right, badges.right)
            assertEquals(badges.width - badges.paddingStart, firstBadge.right)
          } else {
            assertEquals(title.appNameView.left, badges.left)
            assertEquals(badges.paddingStart, firstBadge.left)
          }
          for (index in abis.indices) {
            val badge = badges.getChildAt(index)
            val node = AccessibilityNodeInfoCompat.wrap(badge.createAccessibilityNodeInfo())
            assertEquals("ABI ${abis[index]}", node.contentDescription.toString())
            // A description alone lets TalkBack absorb this into a focusable ancestor.
            assertTrue(node.isScreenReaderFocusable)
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, badge.importantForAccessibility)
            assertEquals(index % 2 == 0, badge.alpha == 1f)
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            val location = IntArray(2)
            badge.getLocationOnScreen(location)
            assertEquals(Rect(location[0], location[1], location[0] + badge.width, location[1] + badge.height), bounds)
            assertEquals((42 * context.resources.displayMetrics.density + 0.5f).toInt(), bounds.width())
            assertEquals((28 * context.resources.displayMetrics.density + 0.5f).toInt(), bounds.height())
            val titleLocation = IntArray(2)
            title.getLocationOnScreen(titleLocation)
            bounds.offset(-titleLocation[0], -titleLocation[1])
            assertTrue(bounds.top >= title.extraInfoView.bottom)
            assertFalse(bounds.contains(title.iconView.left, title.iconView.top))
            assertEquals(abis[index] == Constants.MULTI_ARCH, node.isClickable)
          }
          badges.getChildAt(abis.lastIndex).performClick()
          assertEquals(1, clicks)
          for (visibility in listOf(View.INVISIBLE, View.GONE)) {
            val hiddenBadge = badges.getChildAt(0)
            hiddenBadge.visibility = visibility
            val accessibleChildren = ArrayList<View>()
            badges.addChildrenForAccessibility(accessibleChildren)
            assertFalse(accessibleChildren.contains(hiddenBadge))
            assertTrue(accessibleChildren.contains(badges.getChildAt(1)))
          }
          title.setAbiLabels(listOf(AbiLabelNode(Constants.ARMV8, true, "arm64-v8a", true)), tinted)
          assertEquals(1, badges.childCount)
          assertTrue(AccessibilityNodeInfoCompat.wrap(badges.getChildAt(0).createAccessibilityNodeInfo()).isScreenReaderFocusable)
          title.setAbiLabels(emptyList(), tinted)
          assertEquals(0, badges.childCount)
          parent.removeView(title)
        }
      }
    }
  }

  @Test
  fun abiBadgeFitsWhenTheWholeRowIsNarrowerThanOneBadge() {
    withAttachedContainer { parent ->
      val context = ContextThemeWrapper(parent.context, R.style.AppTheme)
      val title = DetailsTitleView(context)
      parent.addView(title)
      title.setAbiLabels(listOf(AbiLabelNode(Constants.ARMV8, true, "arm64-v8a", true)), false)
      val row = title.getChildAt(title.childCount - 1) as ViewGroup
      val badge = row.getChildAt(0)
      val width = (30 * context.resources.displayMetrics.density).toInt()
      for (direction in listOf(View.LAYOUT_DIRECTION_LTR, View.LAYOUT_DIRECTION_RTL)) {
        row.layoutDirection = direction
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        row.layout(0, 0, width, row.measuredHeight)
        val params = badge.layoutParams as ViewGroup.MarginLayoutParams
        assertTrue(badge.width > 0)
        assertEquals(params.leftMargin, badge.left)
        assertEquals(width - params.rightMargin, badge.right)
      }
    }
  }

  private fun withAttachedContainer(block: (FrameLayout) -> Unit) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val activity = instrumentation.startActivitySync(
      Intent(instrumentation.targetContext, TrackActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    try {
      lateinit var parent: FrameLayout
      instrumentation.runOnMainSync {
        parent = FrameLayout(activity)
        activity.addContentView(
          parent,
          ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
      }
      instrumentation.waitForIdleSync()
      instrumentation.runOnMainSync {
        // View.includeForAccessibility() excludes every child without window attachment.
        assertTrue(parent.isAttachedToWindow)
        assertTrue(parent.width > 0 && parent.height > 0)
        block(parent)
      }
    } finally {
      instrumentation.runOnMainSync { activity.finish() }
    }
  }
}
