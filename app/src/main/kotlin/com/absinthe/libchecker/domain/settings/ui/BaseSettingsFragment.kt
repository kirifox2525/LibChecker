package com.absinthe.libchecker.domain.settings.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.updatePadding
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceGroupAdapter
import androidx.preference.PreferenceScreen
import androidx.preference.PreferenceViewHolder
import androidx.preference.TwoStatePreference
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import com.absinthe.libchecker.R
import com.absinthe.libchecker.constant.Constants
import com.absinthe.libchecker.domain.settings.presentation.SettingsViewModel
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.ui.base.IAppBarContainer
import com.absinthe.libchecker.ui.base.ThemedListHost
import com.absinthe.libchecker.ui.base.bindSettingsListAppBar
import com.absinthe.libchecker.ui.preference.buildPreferenceItemRenderState
import com.absinthe.libchecker.ui.preference.findPreferencePosition
import com.absinthe.libchecker.utils.Telemetry
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import rikka.widget.borderview.BorderRecyclerView

internal inline fun dispatchPreferenceClick(
  isInvalidClick: Boolean,
  action: () -> Unit
): Boolean {
  if (isInvalidClick) {
    return false
  }
  action()
  return true
}

abstract class BaseSettingsFragment : PreferenceFragmentCompat() {

  private companion object {
    val NAVIGATION_PREFERENCE_KEYS = setOf(
      APPEARANCE_PREFERENCE_KEY,
      Constants.PREF_ABOUT,
      Constants.PREF_TRANSLATION,
      Constants.PREF_HELP,
      Constants.PREF_RATE,
      Constants.PREF_TELEGRAM
    )
  }

  protected lateinit var prefRecyclerView: RecyclerView
  protected val settingsViewModel: SettingsViewModel by viewModel()
  private val appearance: AppearanceSettingsRepository by inject()
  private val updateBadges = mutableSetOf<String>()
  private var navigationView: View? = null
  private var navigationLayoutChangeListener: View.OnLayoutChangeListener? = null
  protected abstract val preferencesResource: Int
  private var threshold by mutableStateOf(LIB_REFERENCE_THRESHOLD_MIN)

  override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
    setPreferencesFromResource(preferencesResource, rootKey)
    preferenceScreen.useComposeRows()
    threshold = normalizeLibReferenceThreshold(settingsViewModel.getLibReferenceThreshold())
  }

  private fun PreferenceGroup.useComposeRows() {
    for (index in 0 until preferenceCount) {
      val item = getPreference(index)
      item.layoutResource = R.layout.preference_compose
      item.widgetLayoutResource = 0
      if (item is PreferenceGroup) item.useComposeRows()
    }
  }

  // The preference hierarchy owns persistence and visibility. Keep the existing scrolling
  // host for app-bar anchors, blur and restoration, with a single theme for all pooled rows.
  override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
    val list = super.onCreateView(inflater, container, savedInstanceState)
    return ThemedListHost(list, appearance, maxWidthDp = 840) { Dialogs() }
  }

  @Composable
  protected open fun Dialogs() = Unit

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)
    bindSettingsListAppBar(listView as BorderRecyclerView)
  }

  protected fun showUpdateBadge(key: String, visible: Boolean) {
    val changed = if (visible) updateBadges.add(key) else updateBadges.remove(key)
    if (changed) findPreference<Preference>(key)?.let(::rebindVisiblePreference)
  }

  protected fun rebindVisiblePreference(preference: Preference) {
    if (!::prefRecyclerView.isInitialized) return
    val adapter = prefRecyclerView.adapter as? PreferenceGroupAdapter ?: return
    adapter.findPreferencePosition(preference)?.let { adapter.notifyItemChanged(it) }
  }

  private fun selectThreshold(value: Int) {
    val next = normalizeLibReferenceThreshold(value)
    if (next == threshold) return
    threshold = next
    settingsViewModel.setLibReferenceThreshold(next)
    recordPreferenceEvent(Constants.PREF_LIB_REF_THRESHOLD, next.toLong())
  }

  override fun onCreateRecyclerView(
    inflater: LayoutInflater,
    parent: ViewGroup,
    savedInstanceState: Bundle?
  ): RecyclerView {
    val recyclerView =
      super.onCreateRecyclerView(inflater, parent, savedInstanceState) as BorderRecyclerView
    recyclerView.id = android.R.id.list
    (recyclerView.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
    recyclerView.overScrollMode = RecyclerView.OVER_SCROLL_NEVER
    recyclerView.isVerticalScrollBarEnabled = false
    (activity as? IAppBarContainer)?.prepareAppbarContentInset(recyclerView)
    recyclerView.applySettingsBottomPadding()

    val lp = recyclerView.layoutParams
    if (lp is FrameLayout.LayoutParams) {
      lp.rightMargin = recyclerView.context.resources.getDimension(R.dimen.normal_padding).toInt()
      lp.leftMargin = lp.rightMargin
    }

    prefRecyclerView = recyclerView
    return recyclerView
  }

  override fun onCreateAdapter(preferenceScreen: PreferenceScreen): RecyclerView.Adapter<*> {
    return object : PreferenceGroupAdapter(preferenceScreen) {
      override fun onBindViewHolder(holder: PreferenceViewHolder, position: Int) {
        val item = requireNotNull(getItem(position))
        val row = holder.itemView as ComposeView
        row.background = null
        row.setParentCompositionContext((requireView() as ThemedListHost).rowContext)
        val state = buildPreferenceItemRenderState(
          position,
          showChevron = { it.key in NAVIGATION_PREFERENCE_KEYS },
          badgeDescription = { if (it.key in updateBadges) getString(R.string.settings_update_available) else null }
        )
        val choice = item as? ListPreference
        val entries = choice?.entries?.map(CharSequence::toString).orEmpty()
        val selected = choice?.findIndexOfValue(choice.value) ?: -1
        val icon = item.icon
        val label = item.title?.toString().orEmpty()
        val toggle = item as? TwoStatePreference
        row.setContent {
          SettingsRow(
            label, state, icon, entries, selected, threshold,
            onThreshold = ::selectThreshold,
            onSelect = { index ->
              if (choice != null && index != selected) {
                val value = choice.entryValues[index].toString()
                if (choice.callChangeListener(value) && choice.key != Constants.PREF_DARK_MODE) choice.value = value
              }
            },
            onToggle = { checked ->
              if (toggle?.callChangeListener(checked) == true) toggle.isChecked = checked
            },
            onClick = { item.onPreferenceClickListener?.onPreferenceClick(item) }
          )
        }
      }
    }
  }

  override fun onDestroyView() {
    navigationLayoutChangeListener?.let { listener ->
      navigationView?.removeOnLayoutChangeListener(listener)
    }
    navigationLayoutChangeListener = null
    navigationView = null
    super.onDestroyView()
  }

  private fun RecyclerView.applySettingsBottomPadding() {
    val basePadding = resources.getDimensionPixelSize(R.dimen.settings_list_vertical_padding)
    val appNavigationView = activity?.findViewById<View>(R.id.nav_view)
    var systemBarBottomInset = 0

    fun updateBottomPadding() {
      val bottomNavigationView = appNavigationView as? BottomNavigationView
      val bottomNavigationHeight = bottomNavigationView
        ?.height
        ?.takeIf { it > 0 }
      val bottomNavigationBottomMargin = (bottomNavigationView?.layoutParams as? ViewGroup.MarginLayoutParams)
        ?.bottomMargin ?: 0
      updatePadding(
        bottom = calculateSettingsBottomPadding(
          basePadding = basePadding,
          systemBarBottomInset = systemBarBottomInset,
          bottomNavigationHeight = bottomNavigationHeight,
          bottomNavigationBottomMargin = bottomNavigationBottomMargin
        )
      )
    }

    ViewCompat.setOnApplyWindowInsetsListener(this) { _, windowInsets ->
      systemBarBottomInset =
        windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
      updateBottomPadding()
      windowInsets
    }

    val listener =
      View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateBottomPadding() }
    appNavigationView?.addOnLayoutChangeListener(listener)
    navigationView = appNavigationView
    navigationLayoutChangeListener = listener

    doOnAttach {
      it.requestApplyInsets()
      updateBottomPadding()
    }
  }

  protected fun recordPreferenceEvent(key: String, value: Any = "") {
    Telemetry.recordEvent(
      Constants.Event.SETTINGS,
      mapOf(Telemetry.Param.CONTENT to key, Telemetry.Param.VALUE to value)
    )
  }
}
