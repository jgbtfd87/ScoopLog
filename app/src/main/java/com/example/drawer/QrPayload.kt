package com.example.drawer

import android.net.Uri

object QrPayload {
    private val openableSchemes = setOf("http", "https", "mailto", "tel", "sms", "geo")

    fun normalize(raw: String?): String = raw?.trim().orEmpty()

    fun webUri(raw: String?): Uri? {
        val text = normalize(raw)
        if (text.isEmpty()) return null
        val candidate = when {
            text.startsWith("http://", ignoreCase = true) ||
                text.startsWith("https://", ignoreCase = true) -> text
            text.startsWith("www.", ignoreCase = true) -> "https://$text"
            else -> return null
        }
        return Uri.parse(candidate)
    }

    fun openableUri(raw: String?): Uri? {
        webUri(raw)?.let { return it }
        val text = normalize(raw)
        if (text.isEmpty()) return null
        val uri = Uri.parse(text)
        val scheme = uri.scheme?.lowercase() ?: return null
        return if (scheme in openableSchemes) uri else null
    }
}
