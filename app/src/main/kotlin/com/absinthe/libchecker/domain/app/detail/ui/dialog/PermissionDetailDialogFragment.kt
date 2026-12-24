package com.absinthe.libchecker.domain.app.detail.ui.dialog

import android.content.DialogInterface
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.app.detail.model.PermissionDetailBottomSheetState
import com.absinthe.libchecker.domain.app.detail.presentation.DetailViewModel
import com.absinthe.libchecker.domain.app.detail.ui.view.DetailFact
import com.absinthe.libchecker.domain.app.detail.ui.view.DetailFactsSheet
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.base.BaseBottomSheetViewDialogFragment
import com.absinthe.libchecker.utils.extensions.getOrElseRecoverable
import com.absinthe.libchecker.utils.extensions.putArguments
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import timber.log.Timber

const val EXTRA_ORIG_PERM_NAME = "EXTRA_ORIG_PERM_NAME"

class PermissionDetailDialogFragment : BaseBottomSheetViewDialogFragment<DetailFactsSheet>() {

  private val appearance: AppearanceSettingsRepository by inject()
  private val viewModel: DetailViewModel by activityViewModel()
  private val origPermName by lazy {
    arguments?.getString(EXTRA_ORIG_PERM_NAME).orEmpty()
      .substringBefore(" ") // remove maxSdkVersion suffix
  }

  override fun initRootView() = DetailFactsSheet(requireContext(), appearance, R.string.lib_permission_dialog_title)

  override fun init() {
    maxPeekHeightPercentage = 0.75f
    root.bindPermission(PermissionDetailBottomSheetState.Loading(origPermName))
  }

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)

    viewLifecycleOwner.lifecycleScope.launch {
      val state = runCatching {
        PermissionDetailBottomSheetState.Content(
          viewModel.getPermissionDetail(origPermName)
        )
      }.getOrElseRecoverable { exception ->
        Timber.e(exception)
        PermissionDetailBottomSheetState.Unavailable(
          origPermName,
          notFound = exception is PackageManager.NameNotFoundException
        )
      }
      if (this@PermissionDetailDialogFragment.view === view) root.bindPermission(state)
    }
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
    fun newInstance(origPermName: String): PermissionDetailDialogFragment {
      return PermissionDetailDialogFragment().putArguments(EXTRA_ORIG_PERM_NAME to origPermName)
    }

    var isShowing = false
  }
}

internal fun DetailFactsSheet.bindPermission(state: PermissionDetailBottomSheetState) {
  val detail = (state as? PermissionDetailBottomSheetState.Content)?.detail
  val (label, description) = when (state) {
    is PermissionDetailBottomSheetState.Loading -> context.getString(R.string.loading).let { it to it }

    is PermissionDetailBottomSheetState.Unavailable -> {
      context.getString(if (state.notFound) R.string.not_found else R.string.lib_permission_load_failed).let { it to it }
    }

    is PermissionDetailBottomSheetState.Content -> {
      val label = state.detail.label?.takeIf { it.isNotBlank() }?.toString()
        ?: context.getString(R.string.lib_permission_label_not_provided)
      val description = state.detail.description?.takeIf { it.isNotBlank() }?.toString()
        ?: context.getString(R.string.lib_permission_description_not_provided)
      label to description
    }
  }
  bind(
    state.permissionName,
    detail?.icon ?: com.absinthe.lc.rulesbundle.R.drawable.ic_lib_android,
    listOf(
      DetailFact(context.getString(R.string.lib_detail_label_tip), label, R.drawable.ic_label),
      DetailFact(context.getString(R.string.lib_detail_description_tip), description, R.drawable.ic_content)
    ),
    detail?.providerAppName?.let { context.getString(R.string.lib_permission_provided_by_format, it) }
  )
}
