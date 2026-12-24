package com.absinthe.libchecker.domain.app.detail.ui.impl

import android.view.LayoutInflater
import androidx.lifecycle.lifecycleScope
import com.absinthe.libchecker.annotation.NATIVE
import com.absinthe.libchecker.databinding.FragmentLibNativeBinding
import com.absinthe.libchecker.domain.app.detail.navigation.EXTRA_PACKAGE_NAME
import com.absinthe.libchecker.domain.app.detail.ui.base.BaseDetailFragment
import com.absinthe.libchecker.domain.app.detail.ui.base.EXTRA_TYPE
import com.absinthe.libchecker.domain.app.detail.ui.view.DetailTabsView
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.utils.extensions.putArguments
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class NativeAnalysisFragment : BaseDetailFragment<FragmentLibNativeBinding>() {

  private val appearance: AppearanceSettingsRepository by inject()

  override fun inflateBinding(inflater: LayoutInflater) = FragmentLibNativeBinding.inflate(inflater)

  override fun getRecyclerView() = binding.list
  override fun init() {
    super.init()
    binding.tabLayout.install(appearance, "detail_abi_tabs") { abi ->
      if (session == viewModel.tabs.session) viewModel.tabs.selectAbi(abi)
    }
    viewLifecycleOwner.lifecycleScope.launch {
      viewModel.tabs.state.collect { state ->
        if (state.session != session) return@collect
        val choices = if (state.abis.size > 1) state.abis.map { DetailTabsView.Entry(it, it) } else emptyList()
        binding.tabLayout.render(choices, state.selectedAbi)
      }
    }
  }

  companion object {
    fun newInstance(packageName: String): NativeAnalysisFragment {
      return NativeAnalysisFragment().putArguments(
        EXTRA_PACKAGE_NAME to packageName,
        EXTRA_TYPE to NATIVE
      )
    }
  }
}
