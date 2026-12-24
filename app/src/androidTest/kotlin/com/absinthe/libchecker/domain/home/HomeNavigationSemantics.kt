package com.absinthe.libchecker.domain.home

import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.test.platform.app.InstrumentationRegistry
import com.absinthe.libchecker.domain.home.presentation.HomeDestination
import com.absinthe.libchecker.domain.home.ui.labelRes

internal fun SemanticsNodeInteractionsProvider.homeTab(destination: HomeDestination) = onNode(
  hasTestTag("home_${destination.name}") or
    (hasAnyAncestor(hasTestTag("home_floating")) and hasContentDescription(destination.labelForTest())) or
    (hasAnyAncestor(hasTestTag("home_top_tabs")) and hasText(destination.labelForTest()))
)

private fun HomeDestination.labelForTest() = InstrumentationRegistry.getInstrumentation().targetContext.getString(labelRes)
