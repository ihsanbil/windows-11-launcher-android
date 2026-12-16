package com.bilhaqtech.win11launcher.browser

import android.net.Uri
import java.util.Locale

/**
 * Whole-page translation through Google's translation proxy (pages come back on
 * `<host>.translate.goog`, links inside stay translated). WebView has no built-in translator.
 */
object PageTranslate {
    private const val PROXY_SUFFIX = ".translate.goog"

    /** "en-US" / "EN_us" → "en"; blank when the page declares nothing usable. */
    fun primaryLanguage(tag: String?): String =
        tag.orEmpty().trim().trim('"').lowercase(Locale.ROOT).substringBefore('-').substringBefore('_')
            .takeIf { it.length in 2..3 && it.all { c -> c in 'a'..'z' } }.orEmpty()

    fun isTranslated(url: String): Boolean =
        runCatching { Uri.parse(url).host.orEmpty().endsWith(PROXY_SUFFIX) }.getOrDefault(false)

    fun canTranslate(url: String): Boolean =
        (url.startsWith("http://") || url.startsWith("https://")) && !isTranslated(url)

    /** Offer translation when the page says it is written in another language than the UI. */
    fun shouldOffer(url: String, pageLanguage: String, uiLanguage: String): Boolean =
        canTranslate(url) && pageLanguage.isNotEmpty() && pageLanguage != uiLanguage

    fun translateUrl(url: String, target: String): String =
        "https://translate.google.com/translate?sl=auto&tl=$target&hl=$target&u=" + Uri.encode(url)

    /** The address of the page before translation, or null if [url] is not a translated page. */
    fun originalUrl(url: String): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val host = uri.host.orEmpty()
        if (!host.endsWith(PROXY_SUFFIX)) return null
        // The proxy writes "-" as "--" and "." as "-"
        val original = host.removeSuffix(PROXY_SUFFIX)
            .replace("--", "\u0000").replace('-', '.').replace('\u0000', '-')
        val b = uri.buildUpon().scheme("https").encodedAuthority(original).clearQuery()
        uri.queryParameterNames.filterNot { it.startsWith("_x_tr_") }.forEach { name ->
            uri.getQueryParameters(name).forEach { b.appendQueryParameter(name, it) }
        }
        return b.build().toString()
    }

    /** "id" shown in [uiLanguage], e.g. "Indonesian" / "Indonesia". */
    fun displayName(code: String, uiLanguage: String): String =
        Locale(code).getDisplayLanguage(Locale(uiLanguage)).replaceFirstChar { it.titlecase(Locale(uiLanguage)) }.ifBlank { code }
}
