package com.absinthe.libchecker.domain.home.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PointF
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.appcompat.widget.Toolbar
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.ViewGroupCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.doOnDetach
import androidx.core.view.doOnNextLayout
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.absinthe.libchecker.R
import com.absinthe.libchecker.constant.Constants
import com.absinthe.libchecker.databinding.ActivityMainBinding
import com.absinthe.libchecker.domain.app.detail.navigation.EXTRA_PACKAGE_NAME
import com.absinthe.libchecker.domain.app.detail.ui.AppDetailActivity
import com.absinthe.libchecker.domain.app.list.presentation.AppListViewModel
import com.absinthe.libchecker.domain.app.sync.AppListSyncCoordinator
import com.absinthe.libchecker.domain.home.model.HomeToolbarTitleState
import com.absinthe.libchecker.domain.home.presentation.HomeDestination
import com.absinthe.libchecker.domain.home.presentation.HomeNavigationState
import com.absinthe.libchecker.domain.home.presentation.HomeViewModel
import com.absinthe.libchecker.domain.home.presentation.RecentVisitsViewModel
import com.absinthe.libchecker.domain.home.ui.view.HomeToolbarTitle
import com.absinthe.libchecker.domain.snapshot.backup.ui.SnapshotBackupBottomSheetDialogFragment
import com.absinthe.libchecker.domain.statistics.reference.repository.LibReferenceSettingsRepository
import com.absinthe.libchecker.ui.base.BaseActivity
import com.absinthe.libchecker.ui.base.IAppBarContainer
import com.absinthe.libchecker.ui.base.ListInsetsHost
import com.absinthe.libchecker.ui.home.AppListHost
import com.absinthe.libchecker.ui.home.INavViewContainer
import com.absinthe.libchecker.ui.home.RecentVisitItem
import com.absinthe.libchecker.ui.home.StatisticsHost
import com.absinthe.libchecker.ui.navigation.launchDetailPage
import com.absinthe.libchecker.ui.navigation.launchLibReferencePage
import com.absinthe.libchecker.ui.theme.setLibCheckerContent
import com.absinthe.libchecker.utils.LCAppUtils
import com.absinthe.libchecker.utils.Telemetry
import com.absinthe.libchecker.utils.extensions.addBackStateHandler
import com.absinthe.libchecker.utils.extensions.doOnMainThreadIdle
import com.absinthe.libchecker.utils.extensions.isKeyboardShowing
import com.absinthe.libchecker.view.app.FloatingBottomNavigationView
import com.absinthe.libchecker.view.app.FloatingNavigationBar
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationBarView
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import timber.log.Timber

class MainActivity :
  BaseActivity<ActivityMainBinding>(),
  AppListHost,
  StatisticsHost,
  INavViewContainer,
  ListInsetsHost,
  IAppBarContainer {

  private var pendingRestoreUri: Uri? = null
  private val fragmentLifecycleCallbacks =
    object : FragmentManager.FragmentLifecycleCallbacks() {
      override fun onFragmentDetached(fragmentManager: FragmentManager, fragment: Fragment) {
        if (fragment is SnapshotBackupBottomSheetDialogFragment) {
          binding.root.post(::dispatchPendingRestoreUri)
        }
      }
    }

  override fun inflateBinding(inflater: LayoutInflater) = ActivityMainBinding.inflate(inflater)

  private val appListViewModel: AppListViewModel by viewModel()
  private val appSync: AppListSyncCoordinator by viewModel()
  private val referenceSettings: LibReferenceSettingsRepository by inject()
  private val homeViewModel: HomeViewModel by viewModel()
  private val recentVisitsViewModel: RecentVisitsViewModel by viewModel()
  private val appearance by lazy { HomeAppearanceController(binding, appearanceSettings.appearance) }
  private val recentVisits by lazy {
    HomeRecentVisitsController(binding, lifecycleScope, recentVisitsViewModel, appearance::revealNavigation, ::openRecentVisit)
  }
  internal val recentVisitsPopup get() = recentVisits.popup
  private lateinit var pages: HomePagerController
  private val imeController get() = appearance.imeController
  override val keyboardNavigationOffset: Float get() = imeController?.navigationOffset ?: 0f

  override fun registerHomeListInsets(view: View, owner: LifecycleOwner) {
    imeController?.registerList(view, owner)
  }

  override fun observeKeyboardInsets(owner: LifecycleOwner, frame: (WindowInsetsCompat) -> Unit, end: () -> Unit) {
    imeController?.observe(owner, frame, end)
  }

  private var previewDestination by mutableStateOf<HomeDestination?>(null)
  private var statisticsIcon by mutableStateOf(R.drawable.ic_reference_list)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Before Android 11 an inset consumer in the pager can starve sibling overlays.
    ViewGroupCompat.installCompatInsetsDispatch(findViewById(android.R.id.content))
    supportFragmentManager.registerFragmentLifecycleCallbacks(fragmentLifecycleCallbacks, false)
    appearance.navigation.showSidebar(savedInstanceState?.getBoolean("sidebarExpanded") == true)
    initView()
    initObserver()
    homeViewModel.clearApkCache()
    if (savedInstanceState == null) {
      handleIntent(intent)
    } else {
      pendingRestoreUri = savedInstanceState.getString("pendingSnapshotRestore")?.let(Uri::parse)
    }
  }

  override fun onPostCreate(savedInstanceState: Bundle?) {
    super.onPostCreate(savedInstanceState)
    // ViewPager restores its selected item with the view hierarchy.
    pages.syncSelection()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIntent(intent)
  }

  override fun onSaveInstanceState(outState: Bundle) {
    pendingRestoreUri?.let { outState.putString("pendingSnapshotRestore", it.toString()) }
    outState.putBoolean("sidebarExpanded", appearance.navigation.sidebarExpanded)
    super.onSaveInstanceState(outState)
  }

  override fun onResumeFragments() {
    super.onResumeFragments()
    dispatchPendingRestoreUri()
  }

  private fun dispatchPendingRestoreUri() {
    val restoreUri = pendingRestoreUri ?: return
    if (supportFragmentManager.isStateSaved) {
      return
    }
    val tag = SnapshotBackupBottomSheetDialogFragment::class.java.name
    val currentSheet =
      supportFragmentManager.findFragmentByTag(tag) as? SnapshotBackupBottomSheetDialogFragment
    if (currentSheet?.isRemoving == true) {
      return
    }
    if (currentSheet != null) {
      currentSheet.restoreFromLaunchUri(restoreUri)
      pendingRestoreUri = null
    } else if (showBackupBottomSheet(restoreUri)) {
      pendingRestoreUri = null
    }
  }

  private fun showBackupBottomSheet(restoreUri: Uri? = null): Boolean {
    val tag = SnapshotBackupBottomSheetDialogFragment::class.java.name
    if (supportFragmentManager.findFragmentByTag(tag) != null) {
      return false
    }
    return runCatching {
      SnapshotBackupBottomSheetDialogFragment
        .newInstance(restoreUri)
        .showNow(supportFragmentManager, tag)
    }.onFailure(Timber::e).isSuccess
  }

  override fun onDestroy() {
    supportFragmentManager.unregisterFragmentLifecycleCallbacks(fragmentLifecycleCallbacks)
    pages.dispose()
    appearance.dispose()
    recentVisits.dismiss()
    super.onDestroy()
  }

  override fun onPause() {
    recentVisits.dismiss()
    saveToolbarMenuState()
    super.onPause()
  }

  private fun saveToolbarMenuState() {
    if (!isBindingInitialized()) {
      return
    }
    val searchItem = binding.toolbar.menu?.findItem(R.id.search)
    homeViewModel.saveSearch(binding.toolbar.hasExpandedActionView() && searchItem?.isActionViewExpanded == true)
  }

  override fun showNavigationView() = appearance.showNavigationView()

  override fun hideNavigationView() = appearance.hideNavigationView()

  override fun showProgressBar() {
    Timber.d("showProgressBar")
    binding.progressHorizontal.show()
  }

  override fun hideProgressBar() {
    Timber.d("hideProgressBar")
    binding.progressHorizontal.hide()
  }

  override fun scheduleAppbarLiftingStatus(isLifted: Boolean) = appearance.appBar.updateAppbarContentUnderlap(isLifted)

  override fun setAppbarReturnTopRunning(running: Boolean) = appearance.appBar.setAppbarReturnTopRunning(running)

  override fun setBlurDesignEnabled(enabled: Boolean) = appearance.setBlurDesignEnabled(enabled)

  override fun setFloatingNavBarEnabled(enabled: Boolean) = appearance.navigation.setFloatingNavBarEnabled(enabled)

  override fun appListVisibleBottom(list: View): Int = appearance.appListVisibleBottom(list)

  override fun showAppListLight(color: Int, bottom: Boolean) = appearance.showAppListLight(color, bottom)

  override fun clearAppListLight() = appearance.clearAppListLight()

  override fun setLiftOnScrollTargetView(targetView: View) = appearance.appBar.setLiftOnScrollTargetView(targetView)

  override fun prepareAppbarContentInset(targetView: View) = appearance.appBar.prepareAppbarContentInset(targetView)

  override fun updateStatisticsIcon(treemap: Boolean) {
    statisticsIcon = if (treemap) R.drawable.ic_reference_treemap else R.drawable.ic_reference_list
    (binding.navView as NavigationBarView).menu.findItem(R.id.navigation_classify).setIcon(statisticsIcon)
  }

  private fun selectPage(page: HomeDestination) {
    homeViewModel.select(page)
    val navigation = binding.navView as NavigationBarView
    navigation.menu.findItem(page.navigationItemId).isChecked = true
    previewDestination = null
  }

  private fun tapPage(page: HomeDestination) {
    if (page.pageIndex != binding.viewpager.currentItem && imeController?.miniActive == true) {
      imeController?.hideKeyboard(window)
    }
    pages.tap(page)
  }

  private fun initView() {
    val navView = binding.navView as NavigationBarView
    updateStatisticsIcon(referenceSettings.treemapEnabled)
    setSupportActionBar(binding.toolbar)
    binding.toolbar.isBackInvokedCallbackEnabled = false

    binding.apply {
      (container as ViewGroup).bringChildToFront(binding.appbar)
      pages = HomePagerController(this@MainActivity, viewpager, appearance, ::selectPage) { page ->
        previewDestination = page
      }

      navView.apply {
        if (this is BottomNavigationView) {
          appearance.attachBehavior(this)
        }
        requestLayout()
        setOnItemSelectedListener {
          HomeDestination.fromNavigationItemId(it.itemId)?.let { destination ->
            tapPage(destination)
            true
          } ?: false
        }
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
      }
    }

    recentVisits.bind(navView)
    navView.installHomeNavigation(appearanceSettings) {
      if (appearance.navigation.compactPad) return@installHomeNavigation
      val state by homeViewModel.navigation.collectAsStateWithLifecycle()
      HomeNavigation(
        destination = previewDestination ?: state.destination,
        backdrop = appearance.navigation.stockBackdrop,
        refract = appearance.navigation.useRefraction,
        rail = navView !is BottomNavigationView,
        floating = appearance.navigation.useFloatingItems,
        mini = (navView as? FloatingBottomNavigationView)?.mini == true,
        padSidebar = appearance.navigation.pad && appearance.navigation.useFloatingItems,
        toggleSidebar = { appearance.navigation.showSidebar(false) },
        statisticsIcon = statisticsIcon,
        onSelect = ::tapPage,
        onRecent = { page ->
          (navView as FloatingNavigationBar).suppressDragUntilRelease()
          recentVisits.showRecentVisits(navView.findViewById(page.navigationItemId), page == HomeDestination.STATISTICS)
        }
      )
    }

    onBackPressedDispatcher.addBackStateHandler(
      lifecycleOwner = this,
      enabledState = { binding.toolbar.hasExpandedActionView() && !isKeyboardShowing() },
      handler = { binding.toolbar.collapseActionView() }
    )
    appearance.bind(navView)
    setupToolbarTitle()
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        appearanceSettings.appearanceValues.collectLatest { settings ->
          // Keep the existing in-place toggle animation; cancellation coalesces rapid changes.
          delay(300)
          appearance.applySettings(settings)
        }
      }
    }
  }

  override fun pinListItem(source: View, touch: PointF?, item: RecentVisitItem): Boolean = recentVisits.pinListItem(source, touch, item)

  private fun openRecentVisit(item: RecentVisitItem) {
    val visit = item.visit
    if (visit.type != null) {
      launchLibReferencePage(visit.name, item.label, visit.type, visit.referredList?.toTypedArray())
    } else if (item.app != null) {
      launchDetailPage(item.app)
    } else {
      startActivity(Intent(this, AppDetailActivity::class.java).putExtra(EXTRA_PACKAGE_NAME, visit.name))
    }
  }

  private fun setupToolbarTitle() {
    supportActionBar?.title = null
    binding.toolbar.title = null
    val title = LCAppUtils.buildAppTitle(this).toString().trimEnd()
    val compactTitle = binding.navView is BottomNavigationView
    val view = ComposeView(this).apply {
      setLibCheckerContent(appearanceSettings) {
        val navigation by homeViewModel.navigation.collectAsStateWithLifecycle()
        val loading by appSync.toolbarLoading.collectAsStateWithLifecycle(initialValue = false)
        val subpage = navigation.subpage
        if (appearance.navigation.compactPad && subpage == null) {
          PadTopNavigation(
            previewDestination ?: navigation.destination,
            toggleSidebar = { appearance.navigation.showSidebar(true) },
            onSelect = ::tapPage,
            onRecent = { page ->
              binding.navView.doOnNextLayout {
                recentVisits.showRecentVisits(it.findViewById(page.navigationItemId), page == HomeDestination.STATISTICS)
              }
              appearance.navigation.showSidebar(true)
            }
          )
        } else {
          HomeToolbarTitle(
            HomeToolbarTitleState(subpage?.let { getString(it.title) } ?: title, subpage == null && loading),
            showBuildLabel = subpage == null,
            modifier = if (compactTitle) Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp) else Modifier,
            large = compactTitle && subpage == null
          )
        }
      }
    }
    if (compactTitle) {
      binding.appbar.addView(
        view,
        AppBarLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
      )
      val toolbar = binding.toolbar
      view.doOnAttach {
        val observer = toolbar.viewTreeObserver
        val searchLayout = ViewTreeObserver.OnGlobalLayoutListener {
          view.isVisible = !toolbar.hasExpandedActionView()
        }
        observer.addOnGlobalLayoutListener(searchLayout)
        view.doOnDetach {
          if (observer.isAlive) observer.removeOnGlobalLayoutListener(searchLayout)
        }
      }
    } else {
      binding.toolbar.addView(
        view,
        Toolbar.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
          gravity = if (appearance.navigation.pad) Gravity.CENTER else Gravity.START or Gravity.CENTER_VERTICAL
        }
      )
    }
  }

  private fun renderNavigation(state: HomeNavigationState) {
    val bottomNav = binding.navView as? BottomNavigationView
    if (bottomNav != null) {
      val show = state.showBottomNavigation
      if (show && !bottomNav.isVisible) appearance.revealNavigation()
      bottomNav.isVisible = show
    }
    supportActionBar?.setDisplayHomeAsUpEnabled(state.subpage != null)
    binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
  }

  override fun onResume() {
    super.onResume()
    if (appListViewModel.permissionCheckPending) {
      val granted =
        ContextCompat.checkSelfPermission(
          this,
          Constants.GET_INSTALLED_APPS
        ) == PackageManager.PERMISSION_GRANTED
      if (granted) {
        appListViewModel.permissionCheckPending = false
        appSync.initItems()
      }
    }
  }

  private fun handleIntent(intent: Intent) {
    val destination = if (intent.action == Intent.ACTION_VIEW && intent.data?.scheme == "content") {
      pendingRestoreUri = intent.data
      dispatchPendingRestoreUri()
      HomeDestination.SNAPSHOT
    } else {
      HomeDestination.fromLaunchAction(intent.action)
    }
    destination?.let(pages::selectImmediately)
    Telemetry.recordEvent(
      Constants.Event.LAUNCH_ACTION,
      mapOf(Telemetry.Param.VALUE to intent.action.toString())
    )
  }

  private fun initObserver() {
    homeViewModel.navigation.distinctUntilChanged { old, new ->
      old.destination == new.destination && old.subpage == new.subpage
    }.onEach(::renderNavigation).launchIn(lifecycleScope)
    appSync.apply {
      effect.onEach {
        if (it == AppListSyncCoordinator.Effect.ShowApps) {
          pages.selectImmediately(HomeDestination.APP_LIST)
        }
      }.launchIn(lifecycleScope)

      initializeIfNeeded()
      initProgress.map { it != null }.distinctUntilChanged().onEach { initializing ->
        doOnMainThreadIdle {
          if (initializing) hideNavigationView() else showNavigationView()
        }
      }.launchIn(lifecycleScope)
    }
  }
}
