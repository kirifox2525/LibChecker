package com.absinthe.libchecker.domain.about.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.absinthe.libchecker.R
import com.absinthe.libchecker.databinding.FragmentAboutBinding
import com.absinthe.libchecker.domain.about.repository.AboutLibrariesRepository
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.adapter.addSpacingDecoration
import com.absinthe.libchecker.ui.base.BaseFragment
import com.absinthe.libchecker.ui.base.ThemedListHost
import com.absinthe.libchecker.ui.base.bindSettingsListAppBar
import com.absinthe.libchecker.utils.extensions.openUrlInBrowser
import com.mikepenz.aboutlibraries.entity.Library
import kotlinx.coroutines.launch
import me.zhanghai.android.fastscroll.FastScrollerBuilder
import org.koin.android.ext.android.inject

class AboutFragment : BaseFragment<FragmentAboutBinding>() {
  private val repository: AboutLibrariesRepository by inject()
  private val appearance: AppearanceSettingsRepository by inject()
  private var selectedLibraryId: String? = null
  private var message by mutableStateOf<AboutMessage?>(null)

  override fun inflateBinding(inflater: LayoutInflater) = FragmentAboutBinding.inflate(inflater)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    selectedLibraryId = savedInstanceState?.getString(SELECTED_LIBRARY)
  }

  override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
    val list = super.onCreateView(inflater, container, savedInstanceState)
    list.background = null
    return ThemedListHost(list, appearance, maxWidthDp = 840) {
      message?.let { current ->
        AboutMessageDialog(
          message = current,
          openWebsite = { requireContext().openUrlInBrowser(it) },
          dismiss = {
            selectedLibraryId = null
            message = null
          }
        )
      }
    }
  }

  override fun init() {
    val list = binding.root
    bindSettingsListAppBar(list)
    val host = requireView() as ThemedListHost
    val adapter = AboutAdapter(
      parent = { host.rowContext },
      developers = {
        val tag = DevelopersDialogFragment::class.java.name
        if (!childFragmentManager.isStateSaved && childFragmentManager.findFragmentByTag(tag) == null) {
          DevelopersDialogFragment().showNow(childFragmentManager, tag)
        }
      },
      contributors = {
        message = AboutMessage(getString(R.string.about_contributors), getText(R.string.about_contributor_details))
      },
      credits = { message = requireContext().creditsMessage() },
      select = ::openLibrary
    )
    list.adapter = adapter
    list.addSpacingDecoration(resources.getDimensionPixelSize(R.dimen.normal_padding), RecyclerView.HORIZONTAL, ratio = 0f)
    FastScrollerBuilder(list).useMd2Style().build()
    viewLifecycleOwner.lifecycleScope.launch {
      val libraries = repository.libraries()
      adapter.submit(libraries)
      libraries.firstOrNull { it.uniqueId == selectedLibraryId }?.let(::openLibrary)
    }
  }

  override fun onDestroyView() {
    binding.root.adapter = null
    message = null
    super.onDestroyView()
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    outState.putString(SELECTED_LIBRARY, selectedLibraryId)
  }

  private fun openLibrary(library: Library) {
    selectedLibraryId = library.uniqueId
    message = libraryMessage(library)
  }

  private companion object {
    const val SELECTED_LIBRARY = "selectedLibrary"
  }
}

private class AboutAdapter(
  val parent: () -> CompositionContext?,
  val developers: () -> Unit,
  val contributors: () -> Unit,
  val credits: () -> Unit,
  val select: (Library) -> Unit
) : RecyclerView.Adapter<AboutAdapter.Holder>() {
  private var libraries: List<Library>? = null

  init {
    stateRestorationPolicy = StateRestorationPolicy.PREVENT
  }

  fun submit(items: List<Library>) {
    libraries = items
    notifyItemChanged(0)
    if (items.isNotEmpty()) notifyItemRangeInserted(1, items.size)
    stateRestorationPolicy = StateRestorationPolicy.ALLOW
  }

  override fun getItemCount() = 1 + libraries.orEmpty().size

  override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
    ComposeView(parent.context).apply {
      layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
  )

  override fun onBindViewHolder(holder: Holder, position: Int) {
    val items = libraries
    val library = items?.getOrNull(position - 1)
    holder.view.setParentCompositionContext(parent())
    holder.view.setContent {
      if (library == null) {
        AboutHeader(items == null, items.isNullOrEmpty(), developers, contributors, credits)
      } else {
        LibraryRow(library, first = position == 1, last = position == items.size) { select(library) }
      }
    }
  }

  class Holder(val view: ComposeView) : RecyclerView.ViewHolder(view)
}
