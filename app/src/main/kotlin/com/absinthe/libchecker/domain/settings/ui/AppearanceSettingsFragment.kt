package com.absinthe.libchecker.domain.settings.ui

import android.os.Bundle
import android.text.Html
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.ListPreference
import androidx.preference.PreferenceDataStore
import androidx.preference.TwoStatePreference
import com.absinthe.libchecker.R
import com.absinthe.libchecker.constant.Constants
import com.absinthe.libchecker.domain.settings.model.LocalePreferenceSummary
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettings
import com.absinthe.libchecker.domain.settings.repository.NavigationEffect
import com.absinthe.libchecker.ui.base.ThemeTransitionController
import com.absinthe.libchecker.utils.OsUtils
import kotlinx.coroutines.launch
import timber.log.Timber

class AppearanceSettingsFragment : BaseSettingsFragment() {
  override val preferencesResource = R.xml.settings_appearance

  private val appearanceStore = object : PreferenceDataStore() {
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = with(settingsViewModel.appearance) {
      when (key) {
        Constants.PREF_AMOLED_THEME -> isAmoledTheme
        Constants.PREF_MATERIAL_COLORS -> useMaterialColors
        Constants.PREF_BLUR_DESIGN -> isBlurDesign
        Constants.PREF_FLOATING_NAV_BAR -> isFloatingNavBar
        Constants.PREF_COLORFUL_ICON -> colorfulRuleIcon
        Constants.PREF_LEGACY_SNAPSHOT_DETAIL -> settingsViewModel.legacySnapshotDetail
        else -> error("Unknown appearance toggle: $key")
      }
    }

    override fun putBoolean(key: String?, value: Boolean) {
      when (key) {
        Constants.PREF_AMOLED_THEME -> settingsViewModel.setAmoledTheme(value)
        Constants.PREF_MATERIAL_COLORS -> settingsViewModel.setMaterialColors(value)
        Constants.PREF_BLUR_DESIGN -> settingsViewModel.setBlurDesign(value)
        Constants.PREF_FLOATING_NAV_BAR -> settingsViewModel.setFloatingNavBar(value)
        Constants.PREF_COLORFUL_ICON -> settingsViewModel.setColorfulRuleIcon(value)
        Constants.PREF_LEGACY_SNAPSHOT_DETAIL -> settingsViewModel.setLegacySnapshotDetail(value)
        else -> error("Unknown appearance toggle: $key")
      }
    }

    override fun getString(key: String?, defValue: String?): String? = when (key) {
      Constants.PREF_DARK_MODE -> settingsViewModel.appearance.darkMode
      Constants.PREF_LOCALE -> settingsViewModel.appearance.localeTag ?: defValue
      else -> error("Unknown appearance choice: $key")
    }

    override fun putString(key: String?, value: String?) {
      when (key) {
        Constants.PREF_DARK_MODE -> settingsViewModel.selectDarkMode(requireNotNull(value))
        Constants.PREF_LOCALE -> settingsViewModel.selectLocale(requireNotNull(value))
        else -> error("Unknown appearance choice: $key")
      }
    }
  }

  override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
    // Set the store before inflation so even default initialization goes through the repositories.
    preferenceManager.preferenceDataStore = appearanceStore
    super.onCreatePreferences(savedInstanceState, rootKey)
    for (key in TOGGLE_KEYS) {
      findPreference<TwoStatePreference>(key)?.apply {
        isChecked = appearanceStore.getBoolean(key, false)
        setOnPreferenceChangeListener { _, newValue ->
          recordPreferenceEvent(key, newValue)
          true
        }
      }
    }
    for (key in listOf(Constants.PREF_DARK_MODE, Constants.PREF_LOCALE)) {
      findPreference<ListPreference>(key)?.apply {
        value = appearanceStore.getString(key, value)
      }
    }
    findPreference<TwoStatePreference>(Constants.PREF_MATERIAL_COLORS)?.isVisible = OsUtils.atLeastS()
    findPreference<ListPreference>(Constants.PREF_NAVIGATION_EFFECT)?.apply {
      isVisible = OsUtils.atLeastT()
      summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
      setOnPreferenceChangeListener { _, value ->
        val effect = NavigationEffect.fromKey(value as? String) ?: return@setOnPreferenceChangeListener false
        settingsViewModel.setNavigationEffect(effect)
        true
      }
    }
    bindNavigationAppearance(settingsViewModel.appearance)
    findPreference<TwoStatePreference>(Constants.PREF_BLUR_DESIGN)?.isVisible = OsUtils.atLeastT()
    val languagePreference =
      findPreference<ListPreference>(Constants.PREF_LOCALE)?.apply {
        isVisible = !OsUtils.atLeastT()
        setOnPreferenceChangeListener { _, newValue ->
          if (newValue is String) {
            val locale = settingsViewModel.selectLocale(newValue)
            Timber.d("Locale = $locale")
            activity?.recreate()
          }
          true
        }
      }
    findPreference<ListPreference>(Constants.PREF_DARK_MODE)?.apply {
      summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
      setIcon(darkModePreferenceIconRes(value))
      setOnPreferenceChangeListener { _, newValue ->
        val selectedValue = newValue.toString()
        val nightMode = settingsViewModel.selectDarkMode(selectedValue)
        val applyPreferencePresentation = {
          value = selectedValue
          setIcon(darkModePreferenceIconRes(selectedValue))
        }
        val hostActivity = activity
        if (hostActivity is AppCompatActivity) {
          ThemeTransitionController.applyNightMode(
            activity = hostActivity,
            nightMode = nightMode,
            onWindowHidden = applyPreferencePresentation
          )
        } else {
          applyPreferencePresentation()
          AppCompatDelegate.setDefaultNightMode(nightMode)
        }
        true
      }
    }
    languagePreference?.let(::bindLocalePreference)
  }

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)
    viewLifecycleOwner.lifecycleScope.launch {
      viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
        settingsViewModel.appearanceValues.collect { settings ->
          bindNavigationAppearance(settings)
          for (key in TOGGLE_KEYS) {
            findPreference<TwoStatePreference>(key)?.isChecked = appearanceStore.getBoolean(key, false)
          }
        }
      }
    }
  }

  private fun bindNavigationAppearance(settings: AppearanceSettings) {
    findPreference<TwoStatePreference>(Constants.PREF_MATERIAL_COLORS)?.setSummary(
      if (settings.useMaterialColors) R.string.appearance_colors_wallpaper else R.string.appearance_colors_default
    )
    findPreference<TwoStatePreference>(Constants.PREF_FLOATING_NAV_BAR)?.setSummary(
      if (settings.isFloatingNavBar) R.string.floating_nav_bar_summary else R.string.appearance_navigation_classic
    )
    findPreference<ListPreference>(Constants.PREF_NAVIGATION_EFFECT)?.apply {
      val effects = NavigationEffect.entries.filter { it != NavigationEffect.GLASS || settings.isFloatingNavBar }
      val choicesChanged = entryValues?.size != effects.size
      entries = effects.map {
        getString(
          when (it) {
            NavigationEffect.OFF -> R.string.appearance_navigation_off
            NavigationEffect.BLUR -> R.string.appearance_navigation_blur
            NavigationEffect.GLASS -> R.string.appearance_navigation_glass
          }
        )
      }.toTypedArray()
      entryValues = effects.map { it.key }.toTypedArray()
      value = settings.effectiveNavigationEffect.key
      // ListPreference does not notify the adapter when only the available choices change.
      if (choicesChanged) rebindVisiblePreference(this)
    }
  }

  private companion object {
    val TOGGLE_KEYS = listOf(
      Constants.PREF_MATERIAL_COLORS,
      Constants.PREF_AMOLED_THEME,
      Constants.PREF_BLUR_DESIGN,
      Constants.PREF_FLOATING_NAV_BAR,
      Constants.PREF_COLORFUL_ICON,
      Constants.PREF_LEGACY_SNAPSHOT_DETAIL
    )
  }

  private fun bindLocalePreference(languagePreference: ListPreference) {
    if (!languagePreference.isVisible) return
    val tag = languagePreference.value
    val displayData = settingsViewModel.buildLocalePreferenceData(
      entries = languagePreference.entries.toList(),
      entryValues = languagePreference.entryValues.toList(),
      selectedTag = tag
    )
    displayData.entries.forEach { entry ->
      languagePreference.entries[entry.index] = if (entry.selected) {
        entry.label
      } else {
        Html.fromHtml(entry.label, Html.FROM_HTML_MODE_LEGACY)
      }
    }
    when (val summary = displayData.summary) {
      LocalePreferenceSummary.FollowSystem -> {
        languagePreference.summary = getString(R.string.array_dark_mode_system)
      }

      is LocalePreferenceSummary.LocaleName -> {
        languagePreference.summary = summary.name
      }

      LocalePreferenceSummary.Unchanged -> Unit
    }
  }
}
