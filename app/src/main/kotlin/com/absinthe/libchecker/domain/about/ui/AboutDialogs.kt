package com.absinthe.libchecker.domain.about.ui

import android.content.Context
import android.text.style.URLSpan
import androidx.core.net.toUri
import androidx.core.text.bold
import androidx.core.text.buildSpannedString
import androidx.core.text.inSpans
import com.absinthe.libchecker.R
import com.absinthe.libchecker.constant.URLManager
import com.mikepenz.aboutlibraries.entity.Library

internal data class AboutMessage(val title: String, val body: CharSequence, val website: String? = null)

internal fun Context.creditsMessage(): AboutMessage {
  val credits = buildSpannedString {
    bold { append(getString(R.string.about_acknowledgement)) }
    appendLine()
    appendLine(getString(R.string.resource_declaration))
    for (url in listOf("https://www.iconfont.cn/", "https://pictogrammers.com/library/mdi/")) {
      inSpans(URLSpan(url)) { append(url) }
      appendLine()
    }
    appendLine()
    bold { append(getString(R.string.about_declaration)) }
    appendLine()
    appendLine(getString(R.string.library_declaration))
    appendLine()
    inSpans(URLSpan("${URLManager.DOCS_PAGE}/guide/PRIVACY/")) {
      append(getString(R.string.about_privacy_policy))
    }
  }
  return AboutMessage(getString(R.string.about_credits), credits)
}

internal fun libraryMessage(library: Library): AboutMessage {
  val details = buildSpannedString {
    library.description?.takeIf(String::isNotBlank)?.let { appendLine(it).appendLine() }
    for (developer in library.developers) {
      val name = developer.name?.takeIf(String::isNotBlank) ?: continue
      val url = developer.organisationUrl.webUrl()
      if (url == null) append(name) else inSpans(URLSpan(url)) { append(name) }
      appendLine()
    }
    library.organization?.takeIf { organization -> library.developers.none { it.name == organization.name } }
      ?.let { organization ->
        val url = organization.url.webUrl()
        if (url == null) append(organization.name) else inSpans(URLSpan(url)) { append(organization.name) }
        appendLine()
      }
    append(library.uniqueId)
    library.artifactVersion?.takeIf(String::isNotBlank)?.let { append(':').append(it) }
    for (license in library.licenses.sortedBy { it.name }) {
      append("\n\n")
      bold { append(license.name) }
      license.licenseContent?.takeIf(String::isNotBlank)?.let { append("\n\n").append(it) }
      license.url.webUrl()?.let { url ->
        appendLine()
        inSpans(URLSpan(url)) { append(url) }
      }
    }
  }
  val website = library.website.webUrl() ?: library.scm?.url.webUrl()
  return AboutMessage(library.name, details, website)
}

private fun String?.webUrl(): String? {
  val uri = this?.toUri() ?: return null
  if (uri.scheme !in setOf("https", "http") || uri.host.isNullOrBlank()) return null
  return if (uri.host == "developer.android.com") {
    uri.buildUpon().authority("developer.${URLManager.ANDROID_DEV_HOST}").build().toString()
  } else {
    uri.toString()
  }
}
