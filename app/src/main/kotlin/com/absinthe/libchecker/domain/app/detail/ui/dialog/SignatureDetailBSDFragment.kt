package com.absinthe.libchecker.domain.app.detail.ui.dialog

import androidx.fragment.app.FragmentManager
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.app.detail.presentation.DetailViewModel
import com.absinthe.libchecker.domain.app.detail.ui.view.DetailFact
import com.absinthe.libchecker.domain.app.detail.ui.view.DetailFactsSheet
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.base.BaseBottomSheetViewDialogFragment
import com.absinthe.libchecker.utils.extensions.putArguments
import com.absinthe.libchecker.utils.extensions.unsafeLazy
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.activityViewModel

const val EXTRA_SIGNATURE_DETAIL = "EXTRA_SIGNATURE_DETAIL"

class SignatureDetailBSDFragment : BaseBottomSheetViewDialogFragment<DetailFactsSheet>() {

  private val detail by unsafeLazy { arguments?.getString(EXTRA_SIGNATURE_DETAIL).orEmpty() }
  private val appearance: AppearanceSettingsRepository by inject()
  private val viewModel: DetailViewModel by activityViewModel()

  override fun initRootView() = DetailFactsSheet(requireContext(), appearance, R.string.signature_detail)

  override fun init() {
    maxPeekHeightPercentage = 0.67f
    root.bind(
      "",
      R.drawable.ic_signatures,
      viewModel.buildSignatureDetailItems(detail).map {
        DetailFact(it.type, it.content, copyValue = "${it.type}:${it.content}", copyBlock = detail)
      }
    )
  }

  companion object {
    fun showForPage(manager: FragmentManager, detail: String) {
      val tag = SignatureDetailBSDFragment::class.java.name
      if (manager.isDestroyed || manager.isStateSaved || manager.findFragmentByTag(tag) != null) return
      SignatureDetailBSDFragment().putArguments(
        EXTRA_SIGNATURE_DETAIL to detail
      ).showNow(manager, tag)
    }
  }
}
