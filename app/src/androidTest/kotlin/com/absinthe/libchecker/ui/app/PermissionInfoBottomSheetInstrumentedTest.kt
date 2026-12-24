package com.absinthe.libchecker.ui.app

import android.widget.FrameLayout
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.app.detail.model.PermissionDetailBottomSheetState
import com.absinthe.libchecker.domain.app.detail.model.PermissionDetailContent
import com.absinthe.libchecker.domain.app.detail.ui.dialog.bindPermission
import com.absinthe.libchecker.domain.app.detail.ui.view.DetailFactsSheet
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.domain.snapshot.track.ui.TrackActivity
import org.junit.Rule
import org.junit.Test
import org.koin.core.context.GlobalContext

class PermissionInfoBottomSheetInstrumentedTest {
  @get:Rule val compose = createEmptyComposeRule()

  @Test
  fun loadingThenContentThenLoadingClearsTextAndAccessibility() = withSheet { sheet ->
    show(sheet, PermissionDetailBottomSheetState.Loading(PERMISSION))
    verify(PERMISSION)
    compose.onAllNodesWithText(sheet.context.getString(R.string.loading))[0].assertIsDisplayed()
    compose.onNodeWithText(sheet.context.getString(R.string.not_found)).assertDoesNotExist()

    show(sheet, content("Camera", "Take pictures", "Android"))
    verify("Camera")
    verify("Take pictures")
    verify(PERMISSION)
    verify(sheet.context.getString(R.string.lib_permission_provided_by_format, "Android"))
    compose.onNodeWithText(sheet.context.getString(R.string.loading)).assertDoesNotExist()

    show(sheet, PermissionDetailBottomSheetState.Loading(PERMISSION))
    compose.onNodeWithText("Take pictures").assertDoesNotExist()
    compose.onNodeWithText("Camera").assertDoesNotExist()
  }

  @Test
  fun missingFieldsKeepAvailableContent() = withSheet { sheet ->
    show(sheet, content("Camera", null))
    verify("Camera")
    verify(sheet.context.getString(R.string.lib_permission_description_not_provided))
    compose.onNodeWithText(sheet.context.getString(R.string.not_found)).assertDoesNotExist()

    show(sheet, content(" ", "Take pictures"))
    verify(sheet.context.getString(R.string.lib_permission_label_not_provided))
    verify("Take pictures")
  }

  @Test
  fun queryFailureIsDistinctFromMissingFieldsAndUnknownPermission() = withSheet { sheet ->
    show(sheet, PermissionDetailBottomSheetState.Unavailable(PERMISSION, notFound = false))
    verify(PERMISSION)
    compose.onAllNodesWithText(sheet.context.getString(R.string.lib_permission_load_failed))[0].assertIsDisplayed()
    compose.onNodeWithText(sheet.context.getString(R.string.lib_permission_description_not_provided)).assertDoesNotExist()

    show(sheet, PermissionDetailBottomSheetState.Unavailable(PERMISSION, notFound = true))
    compose.onAllNodesWithText(sheet.context.getString(R.string.not_found))[0].assertIsDisplayed()
    compose.onNodeWithText(sheet.context.getString(R.string.lib_permission_load_failed)).assertDoesNotExist()
  }

  private fun show(sheet: DetailFactsSheet, state: PermissionDetailBottomSheetState) {
    compose.runOnIdle { sheet.bindPermission(state) }
  }

  private fun verify(value: String) {
    compose.onNodeWithText(value).assertIsDisplayed()
  }

  private fun withSheet(block: (DetailFactsSheet) -> Unit) {
    ActivityScenario.launch(TrackActivity::class.java).use { scenario ->
      lateinit var sheet: DetailFactsSheet
      scenario.onActivity { activity ->
        val appearance = GlobalContext.get().get<AppearanceSettingsRepository>()
        sheet = DetailFactsSheet(activity, appearance, R.string.lib_permission_dialog_title)
        val parent = FrameLayout(activity)
        parent.addView(sheet)
        activity.setContentView(parent)
      }
      block(sheet)
    }
  }

  private fun content(label: String?, description: String?, provider: String? = null) = PermissionDetailBottomSheetState.Content(PermissionDetailContent(PERMISSION, null, label, description, provider))

  private companion object {
    const val PERMISSION = "android.permission.CAMERA"
  }
}
