package com.absinthe.libchecker.domain.app.list.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.absinthe.libchecker.R
import com.absinthe.libchecker.constant.Constants
import com.absinthe.libchecker.constant.options.AdvancedOptions
import com.absinthe.libchecker.databinding.FragmentAppListBinding
import com.absinthe.libchecker.domain.app.list.GetAppLightColorUseCase
import com.absinthe.libchecker.domain.app.list.GetRandomAppIconUseCase
import com.absinthe.libchecker.domain.app.list.presentation.AppListUiState
import com.absinthe.libchecker.domain.app.list.presentation.AppListViewModel
import com.absinthe.libchecker.domain.app.list.usecase.BuildAppListUpdatePlanUseCase
import com.absinthe.libchecker.domain.app.list.usecase.ExecuteAppIconPrefetchUseCase
import com.absinthe.libchecker.domain.app.search.HandleAppListSearchCommandUseCase.Result as SearchCommand
import com.absinthe.libchecker.domain.app.sync.AppListSyncCoordinator
import com.absinthe.libchecker.domain.home.recent.RecentVisit
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.base.BaseActivity
import com.absinthe.libchecker.ui.base.BaseListControllerFragment
import com.absinthe.libchecker.ui.base.ThemedListHost
import com.absinthe.libchecker.ui.components.EmptyState
import com.absinthe.libchecker.ui.components.ErrorState
import com.absinthe.libchecker.ui.components.LoadingState
import com.absinthe.libchecker.ui.home.AppListHost
import com.absinthe.libchecker.ui.home.RecentVisitItem
import com.absinthe.libchecker.ui.home.installRecentVisitDrag
import com.absinthe.libchecker.ui.navigation.launchDetailPage
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import com.absinthe.libchecker.utils.Telemetry
import com.absinthe.libchecker.utils.extensions.launchDocument
import com.absinthe.libchecker.utils.showToast
import com.absinthe.libraries.utils.utils.AntiShakeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import timber.log.Timber

const val VF_LOADING = 0
const val VF_LIST = 1
const val VF_INIT = 2
const val VF_REJECT = 3
private const val APP_LIST_FILTER_AND_SORT_OPTIONS =
  AdvancedOptions.SHOW_SYSTEM_APPS or
    AdvancedOptions.SHOW_SYSTEM_FRAMEWORK_APPS or
    AdvancedOptions.SHOW_OVERLAYS or
    AdvancedOptions.SHOW_64_BIT_APPS or
    AdvancedOptions.SHOW_32_BIT_APPS or
    AdvancedOptions.SORT_BY_NAME or
    AdvancedOptions.SORT_BY_UPDATE_TIME or
    AdvancedOptions.SORT_BY_TARGET_API

class AppListFragment : BaseListControllerFragment<FragmentAppListBinding>() {

  override fun inflateBinding(inflater: LayoutInflater) = FragmentAppListBinding.inflate(inflater)

  private val appListViewModel: AppListViewModel by activityViewModel()
  private val appSync: AppListSyncCoordinator by activityViewModel()
  private val getRandomAppIcon: GetRandomAppIconUseCase by inject()
  private val getAppLightColor: GetAppLightColorUseCase by inject()
  private val buildUpdatePlan: BuildAppListUpdatePlanUseCase by inject()
  private val executeAppIconPrefetch: ExecuteAppIconPrefetchUseCase by inject()
  private val appAdapter = AppListRowAdapter { (requireView() as ThemedListHost).rowContext }.apply { setHasStableIds(true) }
  private var showLoading by mutableStateOf(true)
  private var showPermission by mutableStateOf(false)
  private var renderer: AppListRecyclerRenderer? = null
  private val advancedMenuTag = AdvancedMenuBSDFragment::class.java.name
  private val appearanceSettings: AppearanceSettingsRepository by inject()
  private var hasInitializedItems = false
  private var suppressImeOnNextSearchRestore = false

  private lateinit var dumpAppsInfoResultLauncher: ActivityResultLauncher<String>
  private lateinit var queryAllPackagesPermissionLauncher: ActivityResultLauncher<String>

  override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
    val content = super.onCreateView(inflater, container, savedInstanceState)
    return ThemedListHost(content, appearanceSettings)
  }

  override fun init() {
    val context = (context as? BaseActivity<*>) ?: return

    appAdapter.also {
      it.setOnItemClickListener { _, view, position ->
        if (AntiShakeUtils.isInvalidClick(view)) {
          return@setOnItemClickListener
        }
        suppressImeOnNextSearchRestore = searchDelegate.expanded
        activity?.launchDetailPage(appSync.currentAppItem(it.getItem(position)))
      }
      it.stateView =
        ComposeView(context).apply {
          setLibCheckerContent(appearanceSettings) { EmptyState(Modifier.testTag("app_list_empty")) }
          layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
          )
        }
      it.isStateViewEnable = true
    }

    val host = activity as? AppListHost
    val listView = binding.list
    val listRenderer = AppListRecyclerRenderer(
      list = listView,
      adapter = appAdapter,
      scope = viewLifecycleOwner.lifecycleScope,
      buildPlan = buildUpdatePlan,
      getLightColor = getAppLightColor::invoke,
      canShowLight = { isResumed && appearanceSettings.isBlurDesign },
      visibleBottom = { host?.appListVisibleBottom(listView) ?: listView.height },
      showLight = { color, bottom -> host?.showAppListLight(color, bottom) },
      clearLight = { host?.clearAppListLight() },
      cancelReturnTop = { listScreen?.cancelReturnTop() },
      onCommitted = { state ->
        appSync.onListDisplayed()
        flip(VF_LIST)
        isListReady = true
        searchDelegate.onSearchResultsApplied(state.rows.highlightText, state.items.isEmpty())
      },
      onRowsDisplayed = appListViewModel::onRowsDisplayed,
      onFeedbackHandled = appSync::onFeedbackHandled
    )
    renderer = listRenderer
    binding.apply {
      list.apply {
        installRecentVisitDrag(this) { row, position, touch ->
          val rowItem = appAdapter.data.getOrNull(position) ?: return@installRecentVisitDrag false
          val item = appSync.currentAppItem(rowItem)
          val icon = (row as? AppListRowView)?.icon?.drawable ?: return@installRecentVisitDrag false
          (activity as? AppListHost)?.pinListItem(row, touch, RecentVisitItem(RecentVisit(item.packageName), item.label, icon, item)) == true
        }
        wireListScreenChrome(this)
        layoutManager = createListScreenLayoutManager(resources.configuration)
        setHasFixedSize(true)
        // Keep rows covered by the keyboard bound for its return animation, without reloading icons.
        setItemViewCacheSize(6)
        addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
          val firstRow = getChildAt(0) as? AppListRowView ?: return@addOnLayoutChangeListener
          val rowType = getChildViewHolder(firstRow).itemViewType
          recycledViewPool.setMaxRecycledViews(rowType, childCount.coerceIn(5, 16))
        }
        addRecyclerListener { holder ->
          (holder.itemView as? AppListRowView)?.icon?.resetIconToPlaceholder()
        }
        viewLifecycleOwner.lifecycleScope.launch {
          viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            appListViewModel.displayedGeneration.collectLatest { generation ->
              if (generation == null) return@collectLatest
              list.prefetchAdjacentAppIcons(appAdapter, executeAppIconPrefetch) { visible ->
                appListViewModel.prepareViewport(generation, visible)
              }
            }
          }
        }
        listScreen?.installFastScroll(listRenderer::onUserScrolled)
      }
      vfContainer.apply {
        setInAnimation(activity, R.anim.anim_fade_in)
        setOutAnimation(activity, R.anim.anim_fade_out)
        setOnDisplayedChildChangedListener {
          binding.list.updateAppListBottomSpace()
        }
      }
      showLoading = vfContainer.displayedChild == VF_LOADING
      showPermission = vfContainer.displayedChild == VF_REJECT
      loadingView.setLibCheckerContent(appearanceSettings) {
        if (showLoading) LoadingState()
      }
      rejectView.setLibCheckerContent(appearanceSettings) {
        if (showPermission) ErrorState(stringResource(R.string.get_app_list_denied_tip), onRetry = ::requestPackageAccess)
      }
      initView.setProgress(0, false)
      initView.loadingView.setAppIconHighlightProvider { getRandomAppIcon() }
    }

    initObserver()
  }

  private fun requestPackageAccess() {
    if (!::queryAllPackagesPermissionLauncher.isInitialized || binding.vfContainer.displayedChild != VF_REJECT) return
    try {
      queryAllPackagesPermissionLauncher.launch(Constants.GET_INSTALLED_APPS)
    } catch (e: Exception) {
      Timber.e(e)
    }
  }

  override fun onAttach(context: Context) {
    super.onAttach(context)
    dumpAppsInfoResultLauncher =
      registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) {
        appListViewModel.onExportDestination(it)
      }
    queryAllPackagesPermissionLauncher =
      registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted && isAdded) {
          appListViewModel.permissionCheckPending = false
          initApps()
        }
      }
  }

  override fun onResume() {
    super.onResume()
    binding.list.updateAppListBottomSpace()
    if (appSync.initializing) {
      flip(VF_INIT)
      removeMenuProviderPreservingSearch()
    }
  }

  override fun onDestroyView() {
    renderer?.dispose()
    renderer = null
    super.onDestroyView()
  }

  override fun onPause() {
    renderer?.firstVisiblePosition()?.let { appListViewModel.firstVisiblePosition = it }
    renderer?.hideLight()
    super.onPause()
    (activity?.supportFragmentManager?.findFragmentByTag(advancedMenuTag) as? AdvancedMenuBSDFragment)?.dismiss()
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE) renderer?.hideLight()
    val list = binding.list
    val anchor = renderer?.firstVisiblePosition() ?: 0
    val offset = list.layoutManager?.findViewByPosition(anchor)?.let { it.top - list.paddingTop } ?: 0
    val manager = createListScreenLayoutManager(newConfig)
    list.layoutManager = manager
    when (manager) {
      is LinearLayoutManager -> manager.scrollToPositionWithOffset(anchor, offset)
      is StaggeredGridLayoutManager -> manager.scrollToPositionWithOffset(anchor, offset)
    }
  }

  override fun onListQueryChanged(query: String) {
    val shouldReturnTopAfterUpdate = shouldReturnAppListTopAfterSearch(
      previousQuery = appAdapter.highlightText,
      newQuery = query
    )
    val shouldSyncHighlight = appAdapter.highlightText != query
    val action = appListViewModel.onSearchQueryChanged(query)
    if (action != null || shouldSyncHighlight) {
      renderer?.updateHighlight(query)
      updateItems(
        highlightRefresh = true,
        shouldReturnTopAfterUpdate = shouldReturnTopAfterUpdate
      )

      when (action) {
        null, SearchCommand.None -> Unit

        SearchCommand.EasterEgg -> {
          context?.showToast("🥚")
          Telemetry.recordEvent(
            Constants.Event.EASTER_EGG,
            mapOf("EASTER_EGG" to "AppList Search")
          )
        }

        SearchCommand.DebugModeEnabled -> {
          context?.showToast("DEBUG MODE")
        }

        SearchCommand.UserModeEnabled -> {
          context?.showToast("USER MODE")
        }

        is SearchCommand.DumpAppsInfo -> {
          runCatching {
            if (!dumpAppsInfoResultLauncher.launchDocument(requireContext(), action.fileName)) {
              appListViewModel.onExportDestination(null)
            }
          }.onFailure {
            appListViewModel.onExportDestination(null)
            Timber.e(it)
            context?.showToast("Document API not working")
          }
        }
      }
    }
  }

  override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
    menuInflater.inflate(R.menu.app_list_menu, menu)
    bindSearch(menu, appListViewModel.searchQuery.value, suppressImeOnNextSearchRestore)
    suppressImeOnNextSearchRestore = false
  }

  override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
    when (menuItem.itemId) {
      R.id.advanced -> {
        val manager = requireActivity().supportFragmentManager
        if (manager.findFragmentByTag(advancedMenuTag) == null) {
          AdvancedMenuBSDFragment().show(manager, advancedMenuTag)
        }
      }
    }
    return true
  }

  override fun refreshAtTop() {
    if (appSync.isFirstLaunch) {
      initApps()
    } else {
      appSync.requestChange(showLoadingFeedback = true)
    }
  }

  private fun initObserver() {
    val viewScope = viewLifecycleOwner.lifecycleScope
    appListViewModel.uiState.onEach { state ->
      when (state) {
        AppListUiState.Loading -> renderer?.invalidate()

        is AppListUiState.Initializing -> {
          renderer?.invalidate()
          if (isListReady || binding.vfContainer.displayedChild != VF_INIT) {
            isListReady = false
            removeMenuProviderPreservingSearch()
            flip(VF_INIT)
          }
          binding.initView.setProgress(state.progress, true)
        }

        AppListUiState.PermissionRequired -> {
          renderer?.invalidate()
          appSync.onPermissionRequired()
          flip(VF_REJECT)
        }

        is AppListUiState.Content -> renderer?.render(state)
      }
    }.launchIn(viewScope)
    appSync.apply {
      initProgress.onEach { progress ->
        if (progress != null) appListViewModel.showInitialization(progress)
      }.launchIn(viewScope)
      effect.onEach {
        when (it) {
          is AppListSyncCoordinator.Effect.PackageListLoadFailed -> {
            flip(VF_LIST)
            if (it.initializing) {
              restoreListMenu()
              updateItems()
            }
            context?.showToast(R.string.package_list_load_failed)
          }

          AppListSyncCoordinator.Effect.ShowApps -> Unit

          AppListSyncCoordinator.Effect.Initialized -> restoreListMenu()

          AppListSyncCoordinator.Effect.Idle -> {
            initializeHarmonyIfNeeded(::initApps)
          }
        }
      }.launchIn(viewScope)
      displayItemsFlow.onEach { latest ->
        if (latest.items.isEmpty() || (!hasInitializedItems && needsInitialScan)) {
          initApps()
        } else {
          updateItems()
          requestInitialRefresh()
        }
      }.launchIn(viewScope)
    }

    appListViewModel.appListDisplayOptionsChanges.onEach { diff ->
      updateItems(shouldReturnTopAfterUpdate = shouldReturnAppListTopAfterAdvancedMenuChange(diff))
    }.launchIn(viewScope)
  }

  private fun updateItems(
    highlightRefresh: Boolean = false,
    shouldReturnTopAfterUpdate: Boolean = false
  ) {
    renderer?.invalidate(returnTop = shouldReturnTopAfterUpdate)
    if (appSync.initializing) return
    val latest = appSync.latestSnapshot ?: return
    if (latest.items.isNotEmpty()) {
      val position = if (shouldReturnTopAfterUpdate) 0 else renderer?.firstVisiblePosition()
      if (position != null) appListViewModel.firstVisiblePosition = position
      appListViewModel.update(latest, debounceSearch = highlightRefresh)
    }
  }

  private fun flip(page: Int) = viewLifecycleOwnerLiveData.value?.lifecycleScope?.launch(Dispatchers.Main) {
    allowRefreshing = page == VF_LIST
    appListViewModel.permissionCheckPending = page == VF_REJECT
    showLoading = page == VF_LOADING
    showPermission = page == VF_REJECT
    if (binding.vfContainer.displayedChild != page) {
      Timber.d("flip to $page")
      binding.vfContainer.displayedChild = page
    }
    searchDelegate.setVisible(page != VF_INIT)
  }

  private fun initApps() {
    renderer?.invalidate()
    appListViewModel.showInitialization(0)
    hasInitializedItems = true
    flip(VF_INIT)
    activity?.let {
      removeMenuProviderPreservingSearch()
      appSync.initItems()
    }
  }
}

internal fun shouldReturnAppListTopAfterSearch(
  previousQuery: String,
  newQuery: String
): Boolean {
  return previousQuery != newQuery
}

internal fun shouldReturnAppListTopAfterAdvancedMenuChange(displayOptionsDiff: Int): Boolean {
  return displayOptionsDiff and APP_LIST_FILTER_AND_SORT_OPTIONS != 0
}
