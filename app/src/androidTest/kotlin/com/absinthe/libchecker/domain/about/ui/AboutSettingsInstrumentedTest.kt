package com.absinthe.libchecker.domain.about.ui

import android.content.Intent
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.core.view.children
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.platform.view.inspector.WindowInspectorCompat
import com.absinthe.libchecker.R
import com.absinthe.libchecker.constant.Constants
import com.absinthe.libchecker.domain.home.ui.MainActivity
import com.absinthe.libchecker.domain.settings.ui.SettingsContainerFragment
import com.absinthe.libchecker.domain.settings.ui.SettingsFragment
import com.absinthe.libchecker.view.app.BlurCoordinatorLayout
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationBarView
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.entity.License
import com.mikepenz.aboutlibraries.util.withJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.yukonga.miuix.kmp.theme.MiuixTheme

@RunWith(AndroidJUnit4::class)
class AboutSettingsInstrumentedTest {
  @get:Rule val compose = createEmptyComposeRule()

  private val instrumentation = InstrumentationRegistry.getInstrumentation()
  private val context = instrumentation.targetContext

  @Test
  fun aboutRestoresInSettingsAndUpBackAndTabSelectionReturnToTheRoot() {
    launchSettings().use { scenario ->
      scenario.openAbout()
      scenario.recreate()
      scenario.await { it.settingsPage() is AboutFragment && it.toolbarShowsAbout() && it.hasExpectedAboutNavigation() }
      compose.onNodeWithText(context.getString(R.string.settings_about)).assertIsDisplayed()
      scenario.onActivity { activity ->
        val toolbar = activity.findViewById<Toolbar>(R.id.toolbar)
        val up = toolbar.children.filterIsInstance<ImageButton>().single { it.drawable === toolbar.navigationIcon }
        assertTrue(up.performClick())
      }
      scenario.await {
        it.settingsPage() is SettingsFragment && it.findViewById<Toolbar>(R.id.toolbar).navigationIcon == null &&
          it.findViewById<View>(R.id.nav_view).isShown
      }
      scenario.openAbout()
      scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
      scenario.await { it.settingsPage() is SettingsFragment && it.findViewById<View>(R.id.nav_view).isShown }
      scenario.openAbout()
      scenario.onActivity { it.findViewById<NavigationBarView>(R.id.nav_view).selectedItemId = R.id.navigation_app_list }
      scenario.await {
        it.findViewById<NavigationBarView>(R.id.nav_view).selectedItemId == R.id.navigation_app_list &&
          it.findViewById<Toolbar>(R.id.toolbar).navigationIcon == null
      }
      scenario.onActivity { it.findViewById<NavigationBarView>(R.id.nav_view).selectedItemId = R.id.navigation_settings }
      scenario.await { it.settingsPage() is SettingsFragment && it.findViewById<View>(R.id.nav_view).isShown }
    }
  }

  @Test
  fun selectingBundledShapesDisplaysItsAuthorWebsiteAndFullLicenseOffline() {
    val libraries = Libs.Builder().withJson(context, R.raw.aboutlibraries).build().libraries
    val index = libraries.indexOfFirst { it.uniqueId == "com.kyant:shapes" }
    assertTrue(index >= 0)
    val library = libraries[index]
    val license = requireNotNull(library.licenses.single { it.spdxId == "Apache-2.0" }.licenseContent)
    assertTrue(license.contains("TERMS AND CONDITIONS"))

    launchSettings().use { scenario ->
      scenario.openAbout()
      val position = index + 1 // The first row contains the app information.
      scenario.await {
        (it.settingsPage() as? AboutFragment)?.binding?.root?.adapter?.itemCount == libraries.size + 1
      }
      scenario.onActivity {
        val list = (it.settingsPage() as AboutFragment).binding.root
        assertTrue(list.canScrollVertically(1))
        list.scrollToPosition(position)
      }
      scenario.await {
        (it.settingsPage() as AboutFragment).binding.root.findViewHolderForAdapterPosition(position)?.itemView?.isShown == true
      }
      compose.onNodeWithTag(library.uniqueId).performClick()
      compose.onNodeWithText(context.getString(R.string.about_website)).assertIsDisplayed().assertHasClickAction()
      scenario.await {
        WindowInspectorCompat.getGlobalWindowViews().any { window ->
          val message = window.findViewById<TextView>(android.R.id.message)?.text
          message != null && message.contains(license) && message.contains("Kyant") && message.contains(library.uniqueId)
        }
      }
    }
  }

  @Test
  fun draggingAtTheOuterEdgeFastScrollsPastTheInsetLicenseCards() {
    launchSettings().use { scenario ->
      scenario.openAbout()
      scenario.await {
        val list = (it.settingsPage() as AboutFragment).binding.root
        list.findViewHolderForAdapterPosition(1)?.itemView?.isLaidOut == true && list.canScrollVertically(1)
      }
      scenario.onActivity {
        val list = (it.settingsPage() as AboutFragment).binding.root
        val row = requireNotNull(list.findViewHolderForAdapterPosition(1)).itemView
        val inset = list.resources.getDimensionPixelSize(R.dimen.normal_padding)
        assertEquals(inset, row.left)
        assertEquals(list.width - inset, row.right)
        val edge = if (list.layoutDirection == View.LAYOUT_DIRECTION_RTL) 1f else list.width - 1f
        val start = SystemClock.uptimeMillis()
        fun touch(action: Int, y: Float) {
          val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, edge, y, 0)
          list.dispatchTouchEvent(event)
          event.recycle()
        }
        val bottom = (list.height - list.paddingBottom - 1).toFloat()
        touch(MotionEvent.ACTION_DOWN, list.height / 3f)
        touch(MotionEvent.ACTION_MOVE, list.height / 2f)
        touch(MotionEvent.ACTION_MOVE, bottom)
        touch(MotionEvent.ACTION_UP, bottom)
      }
      scenario.await {
        val list = (it.settingsPage() as AboutFragment).binding.root
        (list.layoutManager as LinearLayoutManager).findLastVisibleItemPosition() >= requireNotNull(list.adapter).itemCount * 3 / 4
      }
    }
  }

  @Test
  fun licenseRowsStayCompactAtLargeFontScaleAndScrollWithTheHeader() {
    val apache = License(name = "Apache License 2.0", url = null, spdxId = "Apache-2.0", hash = "apache")
    val namedLicense = License(name = "License with a long display name", url = null, hash = "named")
    val multiple = Library(
      uniqueId = "with-two-licenses",
      name = "Long library name ".repeat(40),
      artifactVersion = "Long version ".repeat(40),
      description = null,
      website = null,
      developers = emptyList(),
      organization = null,
      scm = null,
      licenses = setOf(apache, namedLicense)
    )
    val missing = multiple.copy(uniqueId = "without-licenses", licenses = emptySet())
    val single = multiple.copy(uniqueId = "with-one-license", licenses = setOf(apache))
    launchSettings().use { scenario ->
      scenario.openAbout()
      scenario.await { ((it.settingsPage() as AboutFragment).binding.root.adapter?.itemCount ?: 0) > 1 }
      compose.onNodeWithTag("about_version").assertIsDisplayed()
      val sample = mutableStateOf(multiple)
      lateinit var preview: ComposeView
      scenario.onActivity { activity ->
        preview = ComposeView(activity).apply {
          setContent {
            MiuixTheme {
              CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                LibraryRow(sample.value, first = true, last = true) {}
              }
            }
          }
        }
        activity.addContentView(preview, ViewGroup.LayoutParams(320, ViewGroup.LayoutParams.WRAP_CONTENT))
      }
      fun label(text: String) = compose.onNode(
        hasAnyAncestor(hasTestTag(sample.value.uniqueId)) and hasText(text),
        useUnmergedTree = true
      )
      fun layout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        label(text).assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(results)) }
        return results.single()
      }
      assertEquals(1, layout(multiple.name).lineCount)
      val summary = layout(requireNotNull(multiple.artifactVersion))
      assertEquals(2, summary.lineCount)
      assertTrue(summary.isLineEllipsized(1))
      for (name in listOf("Apache-2.0", namedLicense.name)) {
        val result = layout(name)
        assertEquals(12f, result.layoutInput.style.fontSize.value, 0.01f)
        assertTrue(result.lineCount > 0)
        assertTrue((0 until result.lineCount).none(result::isLineEllipsized))
        assertTrue("$name clipped: ${result.size}", result.getLineBottom(result.lineCount - 1) <= result.size.height + 1f)
        assertTrue((0 until result.lineCount).all { result.getLineRight(it) <= result.size.width + 1f })
        assertEquals(name.length, result.getLineEnd(result.lineCount - 1))
      }
      compose.runOnIdle { sample.value = missing }
      compose.onNodeWithTag(missing.uniqueId).assertIsDisplayed()
      label("Apache-2.0").assertDoesNotExist()
      label(namedLicense.name).assertDoesNotExist()
      compose.runOnIdle { sample.value = single }
      label("Apache-2.0").assertIsDisplayed()
      label(namedLicense.name).assertDoesNotExist()
      scenario.onActivity { activity ->
        (preview.parent as ViewGroup).removeView(preview)
        val list = (activity.settingsPage() as AboutFragment).binding.root
        list.scrollToPosition(requireNotNull(list.adapter).itemCount - 1)
      }
      scenario.await {
        val list = (it.settingsPage() as AboutFragment).binding.root
        list.findViewHolderForAdapterPosition(0) == null &&
          list.findViewHolderForAdapterPosition(requireNotNull(list.adapter).itemCount - 1)?.itemView?.isShown == true
      }
    }
  }

  @Test
  @SdkSuppress(minSdkVersion = 33)
  fun appBarFollowsTheVisibleSettingsListWithAndWithoutBlur() {
    val underlap = BlurCoordinatorLayout::class.java.getDeclaredField("contentUnderlapsAppbar").apply { isAccessible = true }
    launchSettings().use { scenario ->
      scenario.onActivity { it.setBlurDesignEnabled(true) }
      scenario.openAbout()
      scenario.await {
        val list = (it.settingsPage() as AboutFragment).binding.root
        val bar = it.findViewById<AppBarLayout>(R.id.appbar)
        list.paddingTop >= bar.height && list.canScrollVertically(1) &&
          bar.background.alpha == 0 && !underlap.getBoolean(it.findViewById<View>(R.id.container))
      }
      scenario.onActivity { (it.settingsPage() as AboutFragment).binding.root.scrollBy(0, 500) }
      scenario.await {
        it.hasExpectedAboutNavigation() && underlap.getBoolean(it.findViewById<View>(R.id.container)) &&
          !it.findViewById<AppBarLayout>(R.id.appbar).isLifted
      }
      scenario.onActivity { (it.settingsPage() as AboutFragment).binding.root.scrollToPosition(0) }
      scenario.await { !underlap.getBoolean(it.findViewById<View>(R.id.container)) }
      scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
      scenario.await {
        val list = (it.settingsPage() as? SettingsFragment)?.listView
        list?.canScrollVertically(-1) == true && underlap.getBoolean(it.findViewById<View>(R.id.container))
      }
      scenario.onActivity { it.setBlurDesignEnabled(false) }
      scenario.openAbout()
      scenario.await { !it.findViewById<BlurCoordinatorLayout>(R.id.container).blurEnabled }
      scenario.onActivity { (it.settingsPage() as AboutFragment).binding.root.scrollBy(0, 500) }
      scenario.await { it.findViewById<AppBarLayout>(R.id.appbar).isLifted }
    }
  }

  private fun launchSettings(): ActivityScenario<MainActivity> = ActivityScenario.launch(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_APPLICATION_PREFERENCES))

  private fun MainActivity.settingsPage(): Fragment? = supportFragmentManager.fragments
    .filterIsInstance<SettingsContainerFragment>().firstOrNull()
    ?.childFragmentManager?.findFragmentById(R.id.settings_content)?.takeIf { it.isResumed }

  private fun MainActivity.hasExpectedAboutNavigation(): Boolean {
    val navigation = findViewById<NavigationBarView>(R.id.nav_view)
    return if (navigation is BottomNavigationView) navigation.visibility == View.GONE else navigation.isShown
  }

  private fun MainActivity.toolbarShowsAbout(): Boolean {
    return findViewById<Toolbar>(R.id.toolbar).navigationIcon != null
  }

  private fun ActivityScenario<MainActivity>.openAbout() {
    await { (it.settingsPage() as? SettingsFragment)?.listView?.adapter is PreferenceGroupAdapter }
    var position = -1
    onActivity {
      val list = (it.settingsPage() as SettingsFragment).listView
      position = (list.adapter as PreferenceGroupAdapter).getPreferenceAdapterPosition(Constants.PREF_ABOUT)
      assertTrue(position >= 0)
      list.scrollToPosition(position)
    }
    await {
      val list = (it.settingsPage() as? SettingsFragment)?.listView
      list?.findViewHolderForAdapterPosition(position)?.itemView?.isShown == true
    }
    compose.onNodeWithTag(Constants.PREF_ABOUT).performClick()
    await { it.settingsPage() is AboutFragment && it.toolbarShowsAbout() && it.hasExpectedAboutNavigation() }
    compose.onNodeWithText(context.getString(R.string.settings_about)).assertIsDisplayed()
    onActivity { assertEquals(R.id.navigation_settings, it.findViewById<NavigationBarView>(R.id.nav_view).selectedItemId) }
  }

  private fun ActivityScenario<MainActivity>.await(condition: (MainActivity) -> Boolean) {
    val deadline = SystemClock.uptimeMillis() + 10_000L
    do {
      var ready = false
      onActivity { ready = condition(it) }
      if (ready) return
      SystemClock.sleep(16)
    } while (SystemClock.uptimeMillis() < deadline)
    throw AssertionError("Settings navigation did not reach the expected state")
  }
}
