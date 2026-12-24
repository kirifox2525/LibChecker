package com.absinthe.libchecker.domain.settings.ui

import android.app.Instrumentation
import android.app.UiAutomation
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Path
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.fragment.app.Fragment
import androidx.preference.TwoStatePreference
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.absinthe.libchecker.R
import com.absinthe.libchecker.constant.Constants
import com.absinthe.libchecker.domain.home.homeTab
import com.absinthe.libchecker.domain.home.presentation.HomeDestination
import com.absinthe.libchecker.domain.home.ui.MainActivity
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.domain.settings.repository.NavigationEffect
import com.absinthe.libchecker.utils.OsUtils
import com.absinthe.libchecker.view.app.BlurCoordinatorLayout
import com.absinthe.libchecker.view.app.FloatingNavigationBar
import com.absinthe.libchecker.view.drawable.setG2Shape
import com.google.android.material.R as MaterialR
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.navigation.NavigationBarView
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class FloatingNavigationPreferenceInstrumentedTest {
  @get:Rule val compose = createEmptyComposeRule()

  private val appearanceSettings: AppearanceSettingsRepository get() = GlobalContext.get().get()

  @Test
  fun componentMonitorEntryAndServiceRequireAndroid10() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context = instrumentation.targetContext
    val supported = OsUtils.atLeastQ()
    val service = ComponentName(context, "com.absinthe.libchecker.services.ComponentMonitorService")
    val info = context.packageManager.getServiceInfo(service, PackageManager.MATCH_DISABLED_COMPONENTS)
    assertEquals(supported, info.enabled)
    assertEquals(context.packageName + ":monitor", info.processName)
    val intent = Intent(context, MainActivity::class.java).setAction(Intent.ACTION_APPLICATION_PREFERENCES)
    ActivityScenario.launch<MainActivity>(intent).use { scenario ->
      scenario.onActivity { activity ->
        val settings = requireNotNull(activity.settingsFragment())
        val toggle = requireNotNull(settings.findPreference<TwoStatePreference>("componentMonitor"))
        assertEquals(supported, toggle.isVisible)
        assertEquals(supported, toggle.onPreferenceChangeListener != null)
      }
    }
  }

  @Test
  fun settingsIsCreatedOnDemandAndVisibleOnFirstSelection() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
    var activity: MainActivity? = null
    try {
      instrumentation.targetContext.startActivity(
        Intent(instrumentation.targetContext, MainActivity::class.java)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
      )
      val host = instrumentation.waitForMonitorWithTimeout(monitor, 10_000L) as MainActivity
      activity = host
      assertTrue(
        waitUntil(instrumentation) {
          host.findViewById<NavigationBarView>(R.id.nav_view).isLaidOut
        }
      )
      instrumentation.waitForIdleSync()
      instrumentation.runOnMainSync {
        assertTrue(host.settingsFragment() == null)
        val nav = host.findViewById<NavigationBarView>(R.id.nav_view)
        assertEquals(R.id.navigation_app_list, nav.selectedItemId)
        nav.selectedItemId = R.id.navigation_settings
      }
      assertTrue(
        waitUntil(instrumentation) {
          val settings = host.settingsFragment()
          settings?.isResumed == true &&
            settings.listView.findViewHolderForAdapterPosition(1)?.itemView?.getGlobalVisibleRect(Rect()) == true
        }
      )
      instrumentation.runOnMainSync {
        val settings = requireNotNull(host.settingsFragment())
        val settingsView = settings.requireView()
        val visibleBounds = Rect()
        assertTrue(settingsView.getGlobalVisibleRect(visibleBounds))
        assertTrue(visibleBounds.width() > 0 && visibleBounds.height() > 0)
      }
      compose.onNodeWithText(host.getString(R.string.apk_analytics)).assertIsDisplayed()
    } finally {
      instrumentation.runOnMainSync { activity?.finish() }
      instrumentation.removeMonitor(monitor)
    }
  }

  @Test
  fun floatingLibraryBarShowsTheSameFourTabsAsClassic() {
    for (floating in listOf(false, true)) {
      withNavigation(floating) { _, _ ->
        for (tab in HomeDestination.entries) {
          compose.homeTab(tab).assertIsDisplayed()
        }
        compose.homeTab(HomeDestination.SETTINGS).assertIsSelected()
      }
    }
  }

  @Test
  fun bottomNavigationDisableEndsAtItsNativeMeasuredHeight() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    instrumentation.runOnMainSync {
      val context = androidx.appcompat.view.ContextThemeWrapper(instrumentation.targetContext, R.style.AppTheme)
      val nav = com.absinthe.libchecker.view.app.FloatingBottomNavigationView(context)
      nav.inflateMenu(R.menu.bottom_nav_menu)
      nav.labelVisibilityMode = NavigationBarView.LABEL_VISIBILITY_LABELED
      val density = context.resources.displayMetrics.density
      val widthSpec = View.MeasureSpec.makeMeasureSpec((400 * density).toInt(), View.MeasureSpec.EXACTLY)
      val heightSpec = View.MeasureSpec.makeMeasureSpec((200 * density).toInt(), View.MeasureSpec.AT_MOST)
      for (bottomInset in listOf(0, (24 * density).toInt())) {
        nav.setPadding(0, 0, 0, bottomInset)
        nav.setFloatingProgress(0f)
        nav.measure(widthSpec, heightSpec)
        val attachedHeight = nav.measuredHeight
        for (progress in listOf(1f, 0.001f, 0f, 0.001f, 0f)) {
          nav.setFloatingProgress(progress)
          nav.forceLayout()
          nav.measure(widthSpec, heightSpec)
          if (progress == 1f) {
            assertEquals((64 * density).toInt() + bottomInset, nav.measuredHeight)
          } else {
            assertTrue("Height jumped at the attached endpoint", kotlin.math.abs(nav.measuredHeight - attachedHeight) <= 1)
          }
        }
      }
    }
  }

  @Test
  fun floatingNavigationCancelsADragButCommitsOnRelease() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    withNavigation(true) { activity, _ ->
      fun drag(cancelled: Boolean) {
        compose.onNodeWithTag("home_floating").performTouchInput {
          down(Offset(width * 0.84f, centerY))
          moveTo(Offset(width * 0.62f, centerY), delayMillis = 180L)
          advanceEventTime(60L)
          if (cancelled) cancel() else up()
        }
      }
      drag(cancelled = true)
      compose.homeTab(HomeDestination.SETTINGS).assertIsSelected()
      drag(cancelled = false)
      assertTrue(waitUntil(instrumentation) { activity.binding.viewpager.currentItem == 2 })
      compose.homeTab(HomeDestination.SNAPSHOT).assertIsSelected()
    }
  }

  @Test
  fun classicAndFloatingKeepSelectionWhenToggled() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    withNavigation(true) { activity, nav ->
      compose.homeTab(HomeDestination.SETTINGS).assertIsSelected()
      instrumentation.runOnMainSync { activity.setFloatingNavBarEnabled(false) }
      assertTrue(waitUntil(instrumentation) { (nav as FloatingNavigationBar).currentFloatingProgress == 0f })
      compose.homeTab(HomeDestination.SETTINGS).assertIsSelected()
      compose.homeTab(HomeDestination.APP_LIST).performTouchInput { click() }
      assertTrue(waitUntil(instrumentation) { activity.binding.viewpager.currentItem == 0 })
      instrumentation.runOnMainSync { activity.setFloatingNavBarEnabled(true) }
      assertTrue(waitUntil(instrumentation) { (nav as FloatingNavigationBar).currentFloatingProgress == 1f })
      compose.homeTab(HomeDestination.APP_LIST).assertIsSelected()
    }
  }

  @Test
  @SdkSuppress(minSdkVersion = 33)
  fun stockTabsStayInteractiveWhenBlurAndGlassChange() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val original = appearanceSettings.navigationEffect
    try {
      withNavigation(true) { activity, _ ->
        val container = activity.findViewById<BlurCoordinatorLayout>(R.id.container)
        var selected = HomeDestination.SETTINGS
        for ((effect, tab, page) in listOf(
          Triple(NavigationEffect.OFF, HomeDestination.APP_LIST, 0),
          Triple(NavigationEffect.BLUR, HomeDestination.SNAPSHOT, 2),
          Triple(NavigationEffect.GLASS, HomeDestination.SETTINGS, 3)
        )) {
          appearanceSettings.navigationEffect = effect
          assertTrue(
            waitUntil(instrumentation) {
              container.navigationBlurEnabled == (effect != NavigationEffect.OFF) &&
                container.navigationGlassEnabled == (effect == NavigationEffect.GLASS)
            }
          )
          compose.waitUntil(10_000) { compose.homeTab(tab).isDisplayed() }
          compose.homeTab(selected).assertIsSelected()
          compose.homeTab(tab).assertIsDisplayed().performTouchInput { click() }
          assertTrue(waitUntil(instrumentation) { activity.binding.viewpager.currentItem == page })
          compose.homeTab(tab).assertIsSelected()
          selected = tab
        }
      }
    } finally {
      appearanceSettings.navigationEffect = original
    }
  }

  private fun withNavigation(floating: Boolean, block: (MainActivity, NavigationBarView) -> Unit) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val original = appearanceSettings.isFloatingNavBar
    try {
      assertTrue(instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0))
      appearanceSettings.isFloatingNavBar = floating
      val intent = Intent(instrumentation.targetContext, MainActivity::class.java).setAction(Intent.ACTION_APPLICATION_PREFERENCES)
      ActivityScenario.launch<MainActivity>(intent).use { scenario ->
        lateinit var activity: MainActivity
        lateinit var bar: NavigationBarView
        scenario.onActivity {
          activity = it
          bar = it.findViewById(R.id.nav_view)
        }
        assertTrue(
          waitUntil(instrumentation) {
            bar.isLaidOut && bar.isShown && bar.selectedItemId == R.id.navigation_settings &&
              (bar as FloatingNavigationBar).currentFloatingProgress == if (floating) 1f else 0f
          }
        )
        block(activity, bar)
      }
    } finally {
      appearanceSettings.isFloatingNavBar = original
      instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }
  }

  @Test
  fun appbarLiftStateSurvivesAppearanceLayoutChanges() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
    val originalBlur = appearanceSettings.isBlurDesign
    val originalFloating = appearanceSettings.isFloatingNavBar
    var activity: MainActivity? = null
    try {
      assertTrue(instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_90))
      instrumentation.targetContext.startActivity(
        Intent(instrumentation.targetContext, MainActivity::class.java)
          .setAction(Intent.ACTION_APPLICATION_PREFERENCES)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
      )
      val launchedActivity = instrumentation.waitForMonitorWithTimeout(monitor, 10_000L) as MainActivity
      activity = launchedActivity
      assertTrue(
        waitUntil(instrumentation) {
          launchedActivity.settingsFragment()?.let { settings ->
            settings.isResumed && launchedActivity.settingsRecyclerView()?.isLaidOut == true
          } == true
        }
      )
      openAppearance(instrumentation, launchedActivity)
      instrumentation.runOnMainSync {
        if (launchedActivity.preferenceChecked(Constants.PREF_BLUR_DESIGN)) {
          launchedActivity.togglePreference(Constants.PREF_BLUR_DESIGN)
        }
      }
      assertTrue(
        waitUntil(instrumentation) {
          (launchedActivity.findViewById<View>(R.id.container) as? BlurCoordinatorLayout)?.blurEnabled == false
        }
      )
      instrumentation.runOnMainSync {
        val settingsList = requireNotNull(launchedActivity.settingsRecyclerView())
        settingsList.scrollBy(0, settingsList.height)
      }
      assertTrue(
        "AppBar did not lift after scrolling settings",
        waitUntil(instrumentation) {
          launchedActivity.findViewById<AppBarLayout>(R.id.appbar).isLifted
        }
      )

      instrumentation.runOnMainSync {
        launchedActivity.togglePreference(Constants.PREF_FLOATING_NAV_BAR)
      }
      assertAppbarRemainsLiftedDuringTransition(
        instrumentation,
        launchedActivity,
        "Toggling floating navigation cleared the lifted AppBar"
      )
      instrumentation.runOnMainSync {
        launchedActivity.togglePreference(Constants.PREF_FLOATING_NAV_BAR)
      }
      assertAppbarRemainsLiftedDuringTransition(
        instrumentation,
        launchedActivity,
        "Toggling floating navigation back cleared the lifted AppBar"
      )

      instrumentation.runOnMainSync {
        launchedActivity.togglePreference(Constants.PREF_BLUR_DESIGN)
      }
      assertAppbarVisualStateRemainsRaised(
        instrumentation,
        launchedActivity,
        "Enabling blur cleared the raised AppBar"
      )
      assertTrue(
        waitUntil(instrumentation) {
          (launchedActivity.findViewById<View>(R.id.container) as? BlurCoordinatorLayout)?.blurEnabled == true
        }
      )
      val blurContainer = launchedActivity.findViewById<BlurCoordinatorLayout>(R.id.container)
      instrumentation.runOnMainSync {
        launchedActivity.togglePreference(Constants.PREF_FLOATING_NAV_BAR)
      }
      assertAppbarVisualStateRemainsRaised(
        instrumentation,
        launchedActivity,
        "Toggling floating navigation under blur cleared the raised AppBar"
      )
      instrumentation.runOnMainSync {
        launchedActivity.togglePreference(Constants.PREF_FLOATING_NAV_BAR)
      }
      assertAppbarVisualStateRemainsRaised(
        instrumentation,
        launchedActivity,
        "Toggling floating navigation back under blur cleared the raised AppBar"
      )
      instrumentation.runOnMainSync {
        launchedActivity.togglePreference(Constants.PREF_BLUR_DESIGN)
      }
      assertAppbarVisualStateRemainsRaised(
        instrumentation,
        launchedActivity,
        "Disabling blur cleared the lifted AppBar"
      )
      assertSame(
        "Disabling blur reattached the AppBar through a new parent",
        blurContainer,
        launchedActivity.findViewById<View>(R.id.container)
      )
    } finally {
      instrumentation.runOnMainSync { activity?.finish() }
      appearanceSettings.isBlurDesign = originalBlur
      appearanceSettings.isFloatingNavBar = originalFloating
      instrumentation.removeMonitor(monitor)
      instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }
  }

  @Test
  fun preferenceRemainsVisibleWhenSettingsFragmentIsRestoredAfterRotation() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val initialMonitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
    var recreationMonitor: Instrumentation.ActivityMonitor? = null
    var activity: MainActivity? = null
    try {
      assertTrue(instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0))
      instrumentation.targetContext.startActivity(
        Intent(instrumentation.targetContext, MainActivity::class.java)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
      )
      val initialActivity = instrumentation.waitForMonitorWithTimeout(initialMonitor, 10_000L) as MainActivity
      activity = initialActivity
      instrumentation.runOnMainSync {
        initialActivity.findViewById<NavigationBarView>(R.id.nav_view).selectedItemId = R.id.navigation_settings
      }
      openAppearance(instrumentation, initialActivity)
      assertTrue(waitUntil(instrumentation) { initialActivity.floatingNavigationPreferenceVisible() })

      recreationMonitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
      assertTrue(instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_90))
      val recreatedActivity = instrumentation.waitForMonitorWithTimeout(recreationMonitor, 10_000L) as? MainActivity
      assertNotNull("MainActivity was not recreated after rotation", recreatedActivity)
      activity = recreatedActivity
      assertTrue(
        "Floating navigation preference disappeared after SettingsFragment restoration",
        waitUntil(instrumentation) { recreatedActivity?.floatingNavigationPreferenceVisible() == true }
      )
    } finally {
      instrumentation.runOnMainSync { activity?.finish() }
      recreationMonitor?.let(instrumentation::removeMonitor)
      instrumentation.removeMonitor(initialMonitor)
      instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }
  }

  @Test
  fun landscapeBlurCanvasExtendsBehindFloatingRail() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val initialMonitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
    var recreationMonitor: Instrumentation.ActivityMonitor? = null
    var activity: MainActivity? = null
    try {
      assertTrue(instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0))
      instrumentation.targetContext.startActivity(
        Intent(instrumentation.targetContext, MainActivity::class.java)
          .setAction(Intent.ACTION_APPLICATION_PREFERENCES)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
      )
      val initialActivity = instrumentation.waitForMonitorWithTimeout(initialMonitor, 10_000L) as MainActivity
      activity = initialActivity
      assertTrue(waitUntil(instrumentation) { initialActivity.findViewById<View>(R.id.container).isLaidOut })

      recreationMonitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
      assertTrue(instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_90))
      val launchedActivity = instrumentation.waitForMonitorWithTimeout(recreationMonitor, 10_000L) as MainActivity
      activity = launchedActivity
      assertTrue(
        waitUntil(instrumentation) {
          launchedActivity.findViewById<View>(R.id.container).isLaidOut &&
            launchedActivity.findViewById<View>(R.id.nav_view).isLaidOut
        }
      )
      instrumentation.runOnMainSync {
        launchedActivity.setBlurDesignEnabled(true)
        launchedActivity.setFloatingNavBarEnabled(true)
      }
      assertTrue(
        "Landscape blur canvas did not cover the area behind the floating rail",
        waitUntil(instrumentation) {
          val container = launchedActivity.findViewById<View>(R.id.container)
          val rail = launchedActivity.findViewById<View>(R.id.nav_view)
          container.left == 0 && container.paddingStart == rail.right
        }
      )
    } finally {
      instrumentation.runOnMainSync { activity?.finish() }
      recreationMonitor?.let(instrumentation::removeMonitor)
      instrumentation.removeMonitor(initialMonitor)
      instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }
  }

  private fun openAppearance(instrumentation: Instrumentation, activity: MainActivity) {
    assertTrue(waitUntil(instrumentation) { activity.settingsFragment()?.isResumed == true })
    instrumentation.runOnMainSync {
      val settings = requireNotNull(activity.settingsFragment())
      (settings.parentFragment as SettingsContainerFragment).openAppearance()
    }
    assertTrue(
      waitUntil(instrumentation) {
        val settings = activity.settingsFragment()
        settings is AppearanceSettingsFragment && settings.isResumed && settings.listView.childCount > 0
      }
    )
  }

  private fun MainActivity.floatingNavigationPreferenceVisible(): Boolean {
    val settings = settingsFragment() ?: return false
    return settings.findPreference<androidx.preference.Preference>(Constants.PREF_FLOATING_NAV_BAR)?.isVisible == true
  }

  private fun MainActivity.settingsRecyclerView(): RecyclerView? {
    return settingsFragment()?.view?.findViewById(android.R.id.list)
  }

  private fun MainActivity.settingsFragment(): BaseSettingsFragment? {
    return supportFragmentManager.fragments.firstNotNullOfOrNull { it.findSettingsFragment() }
  }

  private fun MainActivity.preferenceChecked(key: String): Boolean {
    return requireNotNull(settingsFragment()?.findPreference<TwoStatePreference>(key)).isChecked
  }

  private fun MainActivity.togglePreference(key: String) {
    val preference = requireNotNull(settingsFragment()?.findPreference<TwoStatePreference>(key))
    val checked = !preference.isChecked
    check(preference.callChangeListener(checked))
    preference.isChecked = checked
  }

  private fun assertAppbarRemainsLiftedDuringTransition(
    instrumentation: Instrumentation,
    activity: MainActivity,
    message: String
  ) {
    val isLifted = AtomicBoolean(false)
    val startedAt = SystemClock.uptimeMillis()
    var state = ""
    val deadline = SystemClock.uptimeMillis() + 1_000L
    while (SystemClock.uptimeMillis() < deadline) {
      instrumentation.runOnMainSync {
        val appbar = activity.findViewById<AppBarLayout>(R.id.appbar)
        val recyclerView = activity.settingsRecyclerView()
        isLifted.set(appbar.isLifted)
        state =
          "after ${SystemClock.uptimeMillis() - startedAt} ms; " +
          "liftOnScroll=${appbar.isLiftOnScroll}; " +
          "container=${activity.findViewById<View>(R.id.container).javaClass.simpleName}; " +
          "canScrollUp=${recyclerView?.canScrollVertically(-1)}; " +
          "children=${recyclerView?.childCount}; layoutRequested=${recyclerView?.isLayoutRequested}"
      }
      assertTrue("$message ($state)", isLifted.get())
      SystemClock.sleep(16L)
    }
  }

  private fun assertAppbarVisualStateRemainsRaised(
    instrumentation: Instrumentation,
    activity: MainActivity,
    message: String
  ) {
    val remainsRaised = AtomicBoolean(false)
    val startedAt = SystemClock.uptimeMillis()
    var state = ""
    val deadline = SystemClock.uptimeMillis() + 1_000L
    while (SystemClock.uptimeMillis() < deadline) {
      instrumentation.runOnMainSync {
        val appbar = activity.findViewById<AppBarLayout>(R.id.appbar)
        val container = activity.findViewById<View>(R.id.container)
        val underlaps = (container as? BlurCoordinatorLayout)?.let {
          BlurCoordinatorLayout::class.java.getDeclaredField("contentUnderlapsAppbar").run {
            isAccessible = true
            getBoolean(it)
          }
        }
        remainsRaised.set(appbar.isLifted || underlaps == true)
        state =
          "after ${SystemClock.uptimeMillis() - startedAt} ms; " +
          "lifted=${appbar.isLifted}; underlaps=$underlaps; container=${container.javaClass.simpleName}"
      }
      assertTrue("$message ($state)", remainsRaised.get())
      SystemClock.sleep(16L)
    }
  }

  private fun Fragment.findSettingsFragment(): BaseSettingsFragment? {
    if (!isAdded) return null
    if (this is BaseSettingsFragment && view != null) return this
    return childFragmentManager.fragments.firstNotNullOfOrNull { it.findSettingsFragment() }
  }

  private fun waitUntil(
    instrumentation: Instrumentation,
    condition: () -> Boolean
  ): Boolean {
    val conditionMet = AtomicBoolean(false)
    val deadline = SystemClock.uptimeMillis() + 10_000L
    while (!conditionMet.get() && SystemClock.uptimeMillis() < deadline) {
      instrumentation.runOnMainSync { conditionMet.set(condition()) }
      if (!conditionMet.get()) SystemClock.sleep(16L)
    }
    return conditionMet.get()
  }
}
