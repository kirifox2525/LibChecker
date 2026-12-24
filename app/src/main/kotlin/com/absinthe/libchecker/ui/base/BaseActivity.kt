package com.absinthe.libchecker.ui.base

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.BadParcelableException
import android.os.Bundle
import android.text.method.TextKeyListener
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewbinding.ViewBinding
import com.absinthe.libchecker.R
import com.absinthe.libchecker.domain.settings.repository.AppearanceSettingsRepository
import com.absinthe.libchecker.utils.OsUtils
import com.absinthe.libchecker.utils.extensions.applySystemBarsMargin
import com.absinthe.libchecker.utils.extensions.applySystemBarsPadding
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import timber.log.Timber

abstract class BaseActivity<VB : ViewBinding> :
  AppCompatActivity(),
  IBinding<VB> {

  override lateinit var binding: VB
  private var appliedLocale: Locale? = null
  protected val appearanceSettings: AppearanceSettingsRepository by lazy { GlobalContext.get().get() }

  override fun attachBaseContext(newBase: Context) {
    val locale = appearanceSettings.currentLocale
    appliedLocale = locale
    Locale.setDefault(locale)
    val configuration = Configuration(newBase.resources.configuration).apply {
      setLocale(locale)
      setLayoutDirection(locale)
    }
    super.attachBaseContext(newBase.createConfigurationContext(configuration))
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    val appliedTheme = appearanceSettings.isAmoledTheme to appearanceSettings.useMaterialColors
    onApplyUserThemeResource(theme, false)
    if (shouldApplyTranslucentSystemBars()) {
      onApplyTranslucentSystemBars()
    }
    super.onCreate(savedInstanceState.discardIfContainsUnreadableParcelable(javaClass.classLoader))
    binding = inflateBinding(layoutInflater).also {
      setContentView(it.root)
    }
    ThemeTransitionController.animateEnterIfNeeded(this)
    if (shouldApplyTranslucentSystemBars()) {
      onApplyContentWindowInsets()
    }
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        launch {
          appearanceSettings.appearanceValues.map { it.isAmoledTheme to it.useMaterialColors }.distinctUntilChanged().collectLatest { colors ->
            if (colors != appliedTheme) {
              // Let the preference thumb settle before freezing the outgoing frame.
              delay(300)
              ThemeTransitionController.recreateWithTransition(this@BaseActivity)
            }
          }
        }
        appearanceSettings.appearanceValues.map { it.isBlurDesign }.distinctUntilChanged().collect(::onBlurDesignChanged)
      }
    }
  }

  override fun onResume() {
    super.onResume()
    if (OsUtils.atLeastT()) {
      if (appliedLocale != appearanceSettings.currentLocale) {
        recreate()
      }
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    ThemeTransitionController.onActivityDestroyed(this)
    releaseTextKeyListeners()
  }

  override fun invalidateMenu() {
    // It will somehow cause a crash when calling super.invalidateMenu() in some cases
    // java.lang.IllegalStateException: The specified child already has a parent. You must call removeView() on the child's parent first.
    runCatching {
      super.invalidateMenu()
    }.onFailure {
      Timber.e(it)
    }
  }

  open fun shouldApplyTranslucentSystemBars(): Boolean {
    return true
  }

  open fun onApplyTranslucentSystemBars() {
    enableEdgeToEdge()
    if (OsUtils.atLeastQ()) {
      window.isNavigationBarContrastEnforced = false
    }
  }

  open fun onApplyContentWindowInsets() {
    binding.root.applySystemBarsPadding(left = true, right = true)
    binding.root.findViewById<View>(R.id.appbar)?.applySystemBarsPadding(top = true)
    binding.root.findViewById<View>(R.id.progress_horizontal)?.applySystemBarsMargin(top = true)
  }

  open fun onApplyUserThemeResource(theme: Resources.Theme, isDecorView: Boolean) {
    // All entry points, including direct APK/detail launches, share the same View bridge.
    // Apply AMOLED last; Material is an opt-in palette, not a different widget style.
    if (!appearanceSettings.useMaterialColors || !OsUtils.atLeastS()) {
      theme.applyStyle(R.style.MiuixPalette, true)
    }
    theme.applyStyle(
      resolveUserThemeOverlay(appearanceSettings.isAmoledTheme, resources.configuration.uiMode),
      true
    )
  }

  protected fun isBindingInitialized(): Boolean {
    return ::binding.isInitialized
  }

  protected open fun onBlurDesignChanged(enabled: Boolean) = Unit

  // TextKeyListener keeps process-wide singletons; release settings callbacks
  // that may otherwise retain a destroyed Activity context.
  private fun releaseTextKeyListeners() {
    runCatching {
      TextKeyListener.Capitalize.values().forEach { capitalize ->
        TextKeyListener.getInstance(false, capitalize).release()
        TextKeyListener.getInstance(true, capitalize).release()
      }
    }.onFailure {
      Timber.w(it)
    }
  }
}

internal fun resolveUserThemeOverlay(isAmoledThemeEnabled: Boolean, uiMode: Int): Int {
  val isNightMode = uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
  return if (isAmoledThemeEnabled && isNightMode) {
    R.style.ThemeOverlay_Amoled
  } else {
    R.style.ThemeOverlay
  }
}

internal fun Bundle?.discardIfContainsUnreadableParcelable(classLoader: ClassLoader?): Bundle? {
  if (this == null) {
    return null
  }
  return runCatching {
    validateParcelableContents(classLoader)
    this
  }.getOrElse { exception ->
    if (exception !is BadParcelableException) throw exception
    Timber.w(exception, "Discarding activity state that cannot be restored")
    null
  }
}

@Suppress("DEPRECATION")
private fun Bundle.validateParcelableContents(classLoader: ClassLoader?) {
  if (classLoader != null) {
    this.classLoader = classLoader
  }
  keySet().forEach { key ->
    when (val value = get(key)) {
      is Bundle -> value.validateParcelableContents(classLoader)
      is Array<*> -> value.filterIsInstance<Bundle>().forEach { it.validateParcelableContents(classLoader) }
      is Iterable<*> -> value.filterIsInstance<Bundle>().forEach { it.validateParcelableContents(classLoader) }
    }
  }
}
