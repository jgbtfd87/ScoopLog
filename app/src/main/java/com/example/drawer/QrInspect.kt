package com.example.drawer

import android.net.Uri

enum class QrKind { WEB, WIFI, PHONE, EMAIL, SMS, GEO, CONTACT, EVENT, TEXT }

data class QrWifi(
    val ssid: String,
    val password: String,
    val security: String,
    val hidden: Boolean
)

data class QrContact(
    val name: String,
    val phone: String,
    val email: String,
    val org: String
)

data class QrEvent(
    val title: String,
    val start: String,
    val end: String,
    val location: String
)

data class QrInspection(
    val raw: String,
    val kind: QrKind,
    val display: String,
    val cleanedUrl: String?,
    val warnings: List<String>,
    val wifi: QrWifi?,
    val contact: QrContact?,
    val event: QrEvent?
)

object QrInspect {
    private val shortHosts = setOf(
        "bit.ly", "t.co", "tinyurl.com", "goo.gl", "ow.ly", "is.gd", "buff.ly", "cutt.ly"
    )
    private val trackingKeys = setOf(
        "fbclid", "gclid", "mc_cid", "mc_eid", "igshid", "si"
    )

    fun inspect(raw: String): QrInspection {
        val text = QrPayload.normalize(raw)
        val wifi = parseWifi(text)
        val contact = parseContact(text)
        val event = parseEvent(text)
        val web = QrPayload.webUri(text)?.toString()
        val kind = when {
            wifi != null -> QrKind.WIFI
            contact != null -> QrKind.CONTACT
            event != null -> QrKind.EVENT
            web != null -> QrKind.WEB
            text.startsWith("tel:", true) -> QrKind.PHONE
            text.startsWith("mailto:", true) || text.startsWith("MATMSG:", true) -> QrKind.EMAIL
            text.startsWith("sms:", true) || text.startsWith("smsto:", true) -> QrKind.SMS
            text.startsWith("geo:", true) -> QrKind.GEO
            else -> QrKind.TEXT
        }
        val cleaned = web?.let { stripTrackers(it) }
        return QrInspection(
            raw = text,
            kind = kind,
            display = cleaned ?: text,
            cleanedUrl = cleaned,
            warnings = if (web != null) warningsFor(web) else emptyList(),
            wifi = wifi,
            contact = contact,
            event = event
        )
    }

    fun parseContact(raw: String): QrContact? {
        val text = QrPayload.normalize(raw)
        return when {
            text.startsWith("BEGIN:VCARD", true) -> QrContact(
                name = vcardField(text, "FN").ifBlank { vcardField(text, "N").replace(";", " ").trim() },
                phone = vcardField(text, "TEL"),
                email = vcardField(text, "EMAIL"),
                org = vcardField(text, "ORG")
            ).takeIf { it.name.isNotBlank() || it.phone.isNotBlank() || it.email.isNotBlank() }
            text.startsWith("MECARD:", true) -> {
                val fields = taggedFields(text.substring(7))
                QrContact(
                    name = fields["N"].orEmpty().replace(",", " ").trim(),
                    phone = fields["TEL"].orEmpty(),
                    email = fields["EMAIL"].orEmpty(),
                    org = fields["ORG"].orEmpty()
                ).takeIf { it.name.isNotBlank() || it.phone.isNotBlank() || it.email.isNotBlank() }
            }
            else -> null
        }
    }

    fun parseEvent(raw: String): QrEvent? {
        val text = QrPayload.normalize(raw)
        if (!text.contains("BEGIN:VEVENT", true)) return null
        return QrEvent(
            title = vcardField(text, "SUMMARY"),
            start = vcardField(text, "DTSTART"),
            end = vcardField(text, "DTEND"),
            location = vcardField(text, "LOCATION")
        ).takeIf { it.title.isNotBlank() || it.start.isNotBlank() }
    }

    private fun vcardField(text: String, key: String): String {
        val regex = Regex("""(?im)^$key(?:;[^:]*)?:(.*)$""")
        return regex.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun taggedFields(body: String): Map<String, String> {
        val fields = mutableMapOf<String, String>()
        body.split(';').forEach { part ->
            val idx = part.indexOf(':')
            if (idx > 0) fields[part.substring(0, idx).uppercase()] = part.substring(idx + 1)
        }
        return fields
    }

    fun stripTrackers(url: String): String {
        val uri = Uri.parse(url)
        if (uri.query.isNullOrBlank()) return url
        val kept = uri.queryParameterNames
            .filterNot { name ->
                val key = name.lowercase()
                key.startsWith("utm_") || key in trackingKeys
            }
            .flatMap { name -> uri.getQueryParameters(name).map { value -> name to value } }
        val builder = uri.buildUpon().clearQuery()
        kept.forEach { (name, value) -> builder.appendQueryParameter(name, value) }
        return builder.build().toString()
    }

    fun warningsFor(url: String): List<String> {
        val uri = Uri.parse(url)
        val host = uri.host.orEmpty().lowercase()
        val warnings = mutableListOf<String>()
        if (uri.scheme.equals("http", true)) warnings += "This link is HTTP, not HTTPS"
        if (host.matches(Regex("""\d{1,3}(\.\d{1,3}){3}"""))) warnings += "This link points at a raw IP address"
        if (host.contains("xn--")) warnings += "This domain uses look-alike encoded letters"
        if (!uri.userInfo.isNullOrBlank()) warnings += "This link hides the real site behind a username"
        if (host in shortHosts) warnings += "This is a shortened link"
        return warnings
    }

    fun parseWifi(raw: String): QrWifi? {
        val text = QrPayload.normalize(raw)
        if (!text.startsWith("WIFI:", true)) return null
        val body = text.substring(5).removeSuffix(";")
        val fields = mutableMapOf<String, String>()
        val current = StringBuilder()
        var key: String? = null
        var i = 0
        while (i < body.length) {
            val c = body[i]
            when {
                c == '\\' && i + 1 < body.length -> {
                    current.append(body[i + 1])
                    i += 2
                    continue
                }
                c == ':' && key == null -> {
                    key = current.toString().uppercase()
                    current.clear()
                }
                c == ';' -> {
                    if (key != null) fields[key] = current.toString()
                    key = null
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        if (key != null) fields[key] = current.toString()
        val ssid = fields["S"].orEmpty()
        if (ssid.isBlank()) return null
        return QrWifi(
            ssid = ssid,
            password = fields["P"].orEmpty(),
            security = fields["T"].orEmpty().ifBlank { "nopass" },
            hidden = fields["H"].equals("true", true)
        )
    }
}
