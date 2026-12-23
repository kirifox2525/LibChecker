package com.absinthe.libchecker.domain.home

import android.content.res.Configuration
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.absinthe.libchecker.R
import com.absinthe.libchecker.constant.Constants
import com.absinthe.libchecker.domain.home.ui.MainActivity
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettings
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.components.AppIcon
import com.absinthe.libchecker.ui.components.ConfirmationDialog
import com.absinthe.libchecker.ui.components.EmptyState
import com.absinthe.libchecker.ui.components.ErrorState
import com.absinthe.libchecker.ui.components.LibCheckerGroup
import com.absinthe.libchecker.ui.components.LibCheckerListRow
import com.absinthe.libchecker.ui.components.LibCheckerScaffold
import com.absinthe.libchecker.ui.components.LoadingState
import com.absinthe.libchecker.ui.components.RuleIcon
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.koin.core.context.GlobalContext
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MiuixInteropInstrumentedTest {
  @get:Rule
  val compose = createAndroidComposeRule<MainActivity>()

  @Test
  fun preferenceRecomposesAlongsideTheExistingHomeLayout() {
    val home = compose.activity
    val view = compose.runOnUiThread {
      ComposeView(home).apply {
        setContent {
          MiuixTheme {
            var enabled by remember { mutableStateOf(false) }
            SwitchPreference(
              title = "Miuix",
              summary = if (enabled) "Enabled" else "Disabled",
              checked = enabled,
              onCheckedChange = { enabled = it }
            )
          }
        }
        home.addContentView(this, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER))
      }
    }
    try {
      compose.onNodeWithText("Disabled").assertIsDisplayed()
      compose.onNodeWithText("Miuix").performClick()
      compose.onNodeWithText("Enabled").assertIsDisplayed()
    } finally {
      compose.runOnUiThread {
        home.findViewById<FrameLayout>(android.R.id.content).removeView(view)
      }
    }
    compose.runOnIdle { assertTrue(home.binding.viewpager.isShown) }
  }

  @Test
  fun themeChangesRespectSystemBarsAndReleaseWithTheFragmentView() {
    val home = compose.activity
    val bars = compose.runOnUiThread { WindowCompat.getInsetsController(home.window, home.window.decorView) }
    fun barIcons() = compose.runOnIdle { bars.isAppearanceLightStatusBars to bars.isAppearanceLightNavigationBars }
    val original = barIcons()
    var surface by mutableStateOf(Color.Unspecified)
    var edgeToEdge by mutableStateOf(true)
    val page = mount {
      val color = MiuixTheme.colorScheme.surface
      SideEffect { surface = color }
      LibCheckerScaffold("LibChecker", edgeToEdge = edgeToEdge) {
        Column(Modifier.fillMaxSize().testTag("body")) {
          LibCheckerGroup(title = "Applications") {
            LibCheckerListRow(
              title = "LibChecker",
              summary = home.packageName,
              leading = { AppIcon(R.mipmap.ic_launcher) },
              onClick = {}
            )
          }
        }
      }
    }
    val view = compose.runOnIdle { page.requireView() as ComposeView }
    try {
      compose.onNodeWithText(home.packageName).assertIsDisplayed()
      assertTrue(surface.luminance() > 0.5f)
      assertEquals(true to true, barIcons())
      val body = compose.onNodeWithTag("body")
      val full = body.getUnclippedBoundsInRoot()
      compose.runOnIdle { edgeToEdge = false }
      val embedded = body.getUnclippedBoundsInRoot()
      assertEquals(original, barIcons())
      compose.runOnIdle {
        val insets = requireNotNull(ViewCompat.getRootWindowInsets(view)).getInsets(
          WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val density = view.resources.displayMetrics.density
        assertTrue(embedded.top.value in 48f..64f)
        assertEquals(view.height.toFloat(), embedded.bottom.value * density, 1f)
        assertEquals(insets.top.toFloat(), (full.top - embedded.top).value * density, 1f)
        assertEquals(insets.bottom.toFloat(), (embedded.bottom - full.bottom).value * density, 1f)
        edgeToEdge = true
      }

      page.settings.value = page.settings.value.copy(darkMode = Constants.DARK_MODE_ON)
      compose.waitUntil(5_000) { surface.luminance() < 0.5f }
      assertTrue(surface != Color.Black)
      assertEquals(false to false, barIcons())
      page.settings.value = page.settings.value.copy(isAmoledTheme = true)
      compose.waitUntil(5_000) { surface == Color.Black }
      page.settings.value = page.settings.value.copy(darkMode = Constants.DARK_MODE_OFF)
      compose.waitUntil(5_000) { surface.luminance() > 0.5f }
      assertEquals(true to true, barIcons())
      val night = home.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
      page.settings.value = page.settings.value.copy(darkMode = Constants.DARK_MODE_FOLLOW_SYSTEM)
      compose.waitForIdle()
      assertEquals(!night, surface.luminance() > 0.5f)
    } finally {
      remove(page)
    }
    assertEquals(original, barIcons())
    compose.runOnIdle { assertFalse(view.hasComposition) }
    compose.waitUntil(5_000) { page.settings.subscriptionCount.value == 0 }
  }

  @Test
  fun largeRtlRowOpensDialogAndBackDismissesOnlyTheOverlay() {
    val home = compose.activity
    val summary = "com.absinthe.libchecker.very.long.package.name.for.large.text"
    var confirms = 0
    var dismissals = 0
    var up = 0
    val page = mount {
      var show by remember { mutableStateOf(false) }
      CompositionLocalProvider(
        LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.6f),
        LocalLayoutDirection provides LayoutDirection.Rtl
      ) {
        LibCheckerScaffold("Apps", edgeToEdge = true, onNavigateUp = { up++ }) {
          LibCheckerListRow(
            title = "LibChecker",
            summary = summary,
            leading = { AppIcon(R.mipmap.ic_launcher, Modifier.testTag("icon")) },
            trailing = { RuleIcon(painterResource(R.drawable.ic_icon_blueprint)) },
            onClick = { show = true }
          )
          ConfirmationDialog(
            visible = show,
            title = "Remove app?",
            message = "This removes the app from the list.",
            confirmLabel = "Remove",
            destructive = true,
            onConfirm = {
              show = false
              confirms++
            },
            onDismiss = {
              show = false
              dismissals++
            }
          )
        }
      }
    }
    try {
      val row = compose.onNodeWithText(summary)
      row.assertIsDisplayed().assertHeightIsAtLeast(68.dp)
      val icon = compose.onNodeWithTag("icon", useUnmergedTree = true).assertWidthIsEqualTo(48.dp)
      assertEquals(row.getUnclippedBoundsInRoot().right.value - 16f, icon.getUnclippedBoundsInRoot().right.value, 1f)
      row.performClick()
      compose.onNodeWithText("Remove").assertIsDisplayed()
      val layout = mutableListOf<TextLayoutResult>()
      compose.onNodeWithText("Remove app?").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layout) }
      assertEquals(ResolvedTextDirection.Ltr, layout.single().getParagraphDirection(0))
      compose.runOnUiThread { home.onBackPressedDispatcher.onBackPressed() }
      compose.onNodeWithText("Remove").assertDoesNotExist()
      assertEquals(1, dismissals)
      assertEquals(0, confirms)
      assertEquals(0, up)
      row.performClick()
      compose.onNodeWithText("Remove").performClick()
      compose.onNodeWithText("Remove").assertDoesNotExist()
      assertEquals(1, confirms)
      assertEquals(1, dismissals)
      compose.onNodeWithContentDescription(home.getString(androidx.appcompat.R.string.abc_action_bar_up_description))
        .performClick()
      assertEquals(1, up)
    } finally {
      remove(page)
    }
  }

  @Test
  fun retryIsExplicitAndLoadingCanResolveToAnEmptyPage() {
    val home = compose.activity
    var loading by mutableStateOf(true)
    var attempts by mutableStateOf(0)
    val page = mount {
      LibCheckerScaffold("Apps") {
        when {
          loading -> LoadingState()

          attempts == 0 -> ErrorState("Failed", onRetry = {
            attempts++
            loading = true
          })

          else -> EmptyState()
        }
      }
    }
    try {
      val progress = compose.onNodeWithText(home.getString(R.string.loading))
      progress.assertIsDisplayed()
      compose.runOnIdle { loading = false }
      compose.onNodeWithText("Failed").assertIsDisplayed()
      assertEquals(0, attempts)
      compose.onNodeWithText(home.getString(R.string.action_retry)).assertHeightIsAtLeast(48.dp).performClick()
      progress.assertIsDisplayed()
      compose.runOnIdle { loading = false }
      compose.onNodeWithText(home.getString(R.string.empty_list)).assertIsDisplayed()
      assertEquals(1, attempts)
    } finally {
      remove(page)
    }
  }

  private fun mount(content: @Composable () -> Unit): TestPage {
    val home = compose.activity
    return compose.runOnUiThread {
      val page = TestPage().apply { render = content }
      home.supportFragmentManager.beginTransaction().add(android.R.id.content, page).commitNow()
      page
    }
  }

  private fun remove(page: TestPage) {
    compose.runOnUiThread { page.parentFragmentManager.beginTransaction().remove(page).commitNow() }
    val home = compose.activity
    compose.runOnIdle { assertTrue(home.binding.viewpager.isShown) }
  }

  class TestPage : Fragment() {
    lateinit var render: @Composable () -> Unit
    lateinit var settings: MutableStateFlow<AppearanceSettings>

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): ComposeView {
      val real = GlobalContext.get().get<AppearanceSettingsRepository>()
      settings = MutableStateFlow(real.appearance.copy(darkMode = Constants.DARK_MODE_OFF, isAmoledTheme = false))
      val isolated = object : AppearanceSettingsRepository by real {
        override val appearance get() = settings.value
        override val appearanceValues = settings
      }
      return ComposeView(requireContext()).apply { setLibCheckerContent(isolated, render) }
    }
  }
}
