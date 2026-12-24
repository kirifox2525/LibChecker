package com.absinthe.libchecker.domain.app.detail.ui.dialog

import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.app.detail.action.AppElfDetail
import com.absinthe.libchecker.domain.app.detail.navigation.EXTRA_PACKAGE_NAME
import com.absinthe.libchecker.domain.app.detail.presentation.DetailViewModel
import com.absinthe.libchecker.domain.app.detail.presentation.DetailViewModel.ElfDetailResult
import com.absinthe.libchecker.domain.app.detail.ui.view.DetailFact
import com.absinthe.libchecker.domain.app.detail.ui.view.DetailFactsSheet
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.base.BaseBottomSheetViewDialogFragment
import com.absinthe.libchecker.utils.extensions.putArguments
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import timber.log.Timber

const val EXTRA_ELF_PATH = "EXTRA_ELF_PATH"
const val EXTRA_RULE_ICON = "EXTRA_RULE_ICON"

class ELFDetailDialogFragment : BaseBottomSheetViewDialogFragment<DetailFactsSheet>() {

  private val appearance: AppearanceSettingsRepository by inject()
  private val viewModel: DetailViewModel by activityViewModel()
  private val packageName by lazy { arguments?.getString(EXTRA_PACKAGE_NAME).orEmpty() }
  private val elfPath by lazy { arguments?.getString(EXTRA_ELF_PATH).orEmpty() }
  private val elfTitle by lazy { elfPath.substringAfterLast('/') }
  private val ruleIcon by lazy {
    arguments?.getInt(EXTRA_RULE_ICON) ?: com.absinthe.lc.rulesbundle.R.drawable.ic_sdk_placeholder
  }

  override fun initRootView() = DetailFactsSheet(requireContext(), appearance, R.string.lib_detail_elf_info)

  override fun init() {
    maxPeekHeightPercentage = 0.67f
    renderElfDetail(null)
  }

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)
    viewLifecycleOwner.lifecycleScope.launch {
      viewModel.elfDetailResults.collect(::handleElfDetailResult)
    }
  }

  override fun onStart() {
    super.onStart()
    viewModel.loadElfDetail(packageName, elfPath)
  }

  private fun handleElfDetailResult(loadResult: ElfDetailResult) {
    if (loadResult.analysisId != viewModel.analysisId || loadResult.packageName != packageName || loadResult.elfPath != elfPath) {
      return
    }
    loadResult.result.onFailure {
      Timber.e(it, "Failed to load ELF detail: $elfPath")
    }.getOrNull()?.let(::renderElfDetail)
  }

  private fun renderElfDetail(info: AppElfDetail?) {
    val loading = getString(R.string.loading)
    val empty = getString(R.string.empty_list)
    root.bind(
      elfTitle,
      ruleIcon,
      listOf(
        DetailFact(getString(R.string.lib_detail_dependency_tip), info?.deps?.joinToString(", ")?.ifBlank { empty } ?: loading, R.drawable.ic_content),
        DetailFact(
          getString(R.string.lib_detail_entry_points_tip),
          info?.entryPoints?.joinToString(System.lineSeparator()) { "◉${Typography.nbsp}$it" }?.ifBlank { empty } ?: loading,
          R.drawable.ic_content
        ),
        DetailFact(
          getString(R.string.lib_detail_optimization_tip),
          when (info?.isStripped) {
            true -> getString(R.string.lib_detail_optimization_on)
            false -> getString(R.string.lib_detail_optimization_off)
            null -> loading
          },
          if (info?.isStripped == true) R.drawable.ic_yes else R.drawable.ic_no
        )
      )
    )
  }

  override fun show(manager: FragmentManager, tag: String?) {
    if (!isShowing) {
      isShowing = true
      super.show(manager, tag)
    }
  }

  override fun onDismiss(dialog: DialogInterface) {
    super.onDismiss(dialog)
    isShowing = false
  }

  companion object {
    fun newInstance(packageName: String, elfPath: String, ruleIcon: Int): ELFDetailDialogFragment {
      return ELFDetailDialogFragment().putArguments(
        EXTRA_PACKAGE_NAME to packageName,
        EXTRA_ELF_PATH to elfPath,
        EXTRA_RULE_ICON to ruleIcon
      )
    }

    var isShowing = false
  }
}
