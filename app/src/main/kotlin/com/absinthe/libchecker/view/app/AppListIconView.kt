package com.absinthe.libchecker.view.app

import android.content.Context
import androidx.appcompat.widget.AppCompatImageView
import coil3.BitmapImage
import coil3.dispose
import coil3.imageLoader
import coil3.load
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.request.error
import coil3.request.placeholder
import com.absinthe.libchecker.domain.app.list.model.AppListItemIconDisplay

/** Same revision, size and placeholder for prefetch, Compose rows and the legacy detail rows. */
internal class AppListIconView(context: Context, style: AppItemView.Style) : AppCompatImageView(context) {
  private val side = style.iconSize
  private val iconPlaceholder = style.newIconPlaceholder(context)
  private var boundIconKey: String? = null

  init {
    setImageDrawable(iconPlaceholder)
    importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
  }

  fun resetIconToPlaceholder() {
    boundIconKey = null
    dispose()
    setImageDrawable(iconPlaceholder)
  }

  fun setIconDisplay(display: AppListItemIconDisplay?) {
    if (display == null) {
      resetIconToPlaceholder()
      return
    }
    val key = display.key.forDisplay(context, side)
    if (boundIconKey == key) return
    boundIconKey = key

    val loader = context.imageLoader
    val cached = loader.memoryCache?.get(MemoryCache.Key(key))?.image as? BitmapImage
    if (cached != null && cached.width == side && cached.height == side) {
      dispose()
      setImageBitmap(cached.bitmap)
      return
    }

    setImageDrawable(iconPlaceholder)
    load(display.packageInfo, loader) {
      memoryCacheKey(key)
      size(side)
      placeholder(iconPlaceholder)
      error(iconPlaceholder)
      crossfade(false)
      listener(onError = { _, _ -> if (boundIconKey == key) boundIconKey = null })
    }
  }
}
