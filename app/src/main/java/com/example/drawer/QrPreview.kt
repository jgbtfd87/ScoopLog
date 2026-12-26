package com.example.drawer

import java.net.HttpURLConnection
import java.net.URL

object QrPreview {
    private val titleRegex = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    fun parseTitle(html: String?): String? {
        val raw = titleRegex.find(html.orEmpty())?.groupValues?.getOrNull(1) ?: return null
        val cleaned = raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.ifEmpty { null }
    }

    fun fetchTitle(url: String): String? {
        return try {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 4000
                readTimeout = 4000
                setRequestProperty("User-Agent", "KeithQR")
            }
            connection.inputStream.bufferedReader().use { reader ->
                parseTitle(reader.readText().take(80_000))
            }
        } catch (_: Exception) {
            null
        }
    }
}
