package com.absinthe.libchecker.domain.app.detail.ui

import android.content.Intent
import androidx.appcompat.widget.SearchView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.app.detail.navigation.EXTRA_PACKAGE_NAME
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DetailMiuixJourneyInstrumentedTest {
  @get:Rule val compose = createEmptyComposeRule()

  @Test
  fun installedDetailTabSearchAndPermissionSheetUseTheSameSource() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val permission = "android.permission.INTERNET"
    val label = context.getString(R.string.ref_category_perm)
    val intent = Intent(context, AppDetailActivity::class.java).putExtra(EXTRA_PACKAGE_NAME, context.packageName)
    ActivityScenario.launch<AppDetailActivity>(intent).use { scenario ->
      compose.waitUntil(30_000) {
        compose.onAllNodes(hasTestTag("detail_package_name")).fetchSemanticsNodes().isNotEmpty()
      }
      compose.onNodeWithTag("detail_package_name").assertIsDisplayed()
      val tabStrip = hasScrollAction() and hasAnyAncestor(hasTestTag("detail_tabs"))
      compose.onNode(tabStrip).performScrollToNode(hasText(label))
      compose.onNodeWithText(label).assertIsDisplayed().performClick().assertIsSelected()
      val declaredPermissions = context.packageManager.getPackageInfo(
        context.packageName,
        android.content.pm.PackageManager.GET_PERMISSIONS
      ).requestedPermissions.orEmpty().mapTo(hashSetOf()) { "detail_row_$it" }
      val anyPermissionRow = SemanticsMatcher("unfiltered permission row") {
        it.config.getOrNull(SemanticsProperties.TestTag) in declaredPermissions
      }
      // First open from the native tab must render rows before search or a vertical scroll.
      val loadedRows = compose.onAllNodes(anyPermissionRow)
      compose.waitUntil(20_000) { loadedRows.fetchSemanticsNodes().isNotEmpty() }
      loadedRows[0].assertIsDisplayed()

      scenario.onActivity { host ->
        val search = host.getToolbar().menu.findItem(R.id.search)
        assertTrue(search.expandActionView())
        (search.actionView as SearchView).apply {
          setQuery(permission, false)
          clearFocus()
        }
      }
      val row = "detail_row_$permission"
      // RecyclerView can briefly keep both the old holder and its replacement
      // attached while animating the filtered result. Assert on the settled row.
      compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag(row)).fetchSemanticsNodes().size == 1 }
      compose.onNodeWithTag(row).assertIsDisplayed().performClick()
      compose.onNode(hasText(permission) and hasAnyAncestor(hasTestTag("detail_sheet_identity"))).assertIsDisplayed()
      compose.onNodeWithText(context.getString(R.string.lib_detail_description_tip)).assertExists()
    }
  }
}
