package com.tomclaw.appsend.util

/**
 * Support contacts (email, WhatsApp, website) for a published app.
 *
 * The Appteka API has no support fields, so contacts travel inside the
 * listing description as a delimited, human-readable block:
 *
 * ```
 * [suporte]
 * E-mail: dev@example.com
 * WhatsApp: +5511999999999
 * Site: https://example.com
 * [/suporte]
 * ```
 *
 * In the official Appteka app the block is plain text at the end of the
 * description; Appteka Forge parses it, hides it from the description and
 * renders a proper Support section with tappable actions.
 */
data class SupportContacts(
    val email: String = "",
    val whatsapp: String = "",
    val site: String = "",
) {
    val isEmpty: Boolean
        get() = email.isBlank() && whatsapp.isBlank() && site.isBlank()
}

object SupportContactsCodec {

    private val blockRegex = Regex(
        """\[\s*(?:suporte|support)\s*](.*?)\[\s*/\s*(?:suporte|support)\s*]""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val emailRegex = Regex(
        """^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$"""
    )

    /** Extracts contacts from a description; empty when there is no block. */
    fun parse(description: String?): SupportContacts {
        val body = description?.let { blockRegex.find(it)?.groupValues?.get(1) }
            ?: return SupportContacts()
        var email = ""
        var whatsapp = ""
        var site = ""
        body.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            val separator = line.indexOfFirst { it == ':' || it == '=' }
            if (separator <= 0) return@forEach
            val key = line.substring(0, separator).trim().lowercase()
                .replace("-", "").replace(" ", "")
            val value = line.substring(separator + 1).trim()
            when (key) {
                "email", "mail" -> email = value
                "whatsapp", "whats", "zap" -> whatsapp = value
                "site", "link", "website", "web", "url" -> site = value
            }
        }
        return SupportContacts(email = email, whatsapp = whatsapp, site = site)
    }

    /** Description without the support block. */
    fun strip(description: String?): String =
        description.orEmpty().replace(blockRegex, "").trim()

    /**
     * Description with exactly one fresh support block appended (any old
     * block is removed first). No block is added when contacts are empty.
     */
    fun append(description: String, contacts: SupportContacts): String {
        val base = strip(description)
        if (contacts.isEmpty) return base
        val lines = mutableListOf("[suporte]")
        if (contacts.email.isNotBlank()) lines += "E-mail: ${contacts.email.trim()}"
        if (contacts.whatsapp.isNotBlank()) {
            lines += "WhatsApp: +${whatsappDigits(contacts.whatsapp)}"
        }
        if (contacts.site.isNotBlank()) lines += "Site: ${normalizeSite(contacts.site)}"
        lines += "[/suporte]"
        val block = lines.joinToString("\n")
        return if (base.isEmpty()) block else "$base\n\n$block"
    }

    fun isValidEmail(email: String): Boolean =
        email.isBlank() || emailRegex.matches(email.trim())

    /** Digits only, e.g. "+55 (11) 99999-9999" -> "5511999999999". */
    fun whatsappDigits(whatsapp: String): String = whatsapp.filter { it.isDigit() }

    /**
     * WhatsApp numbers must carry the country code: 11 to 15 digits,
     * never starting with zero (a local number without country code).
     */
    fun isValidWhatsapp(whatsapp: String): Boolean {
        if (whatsapp.isBlank()) return true
        val digits = whatsappDigits(whatsapp)
        return digits.length in 11..15 && !digits.startsWith("0")
    }

    fun normalizeSite(site: String): String {
        val trimmed = site.trim()
        return if (trimmed.startsWith("http://", true) ||
            trimmed.startsWith("https://", true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun isValidSite(site: String): Boolean {
        if (site.isBlank()) return true
        val normalized = normalizeSite(site)
        val host = normalized.substringAfter("://").substringBefore("/")
            .substringBefore("?").substringBefore("#")
        return host.contains(".") && !host.contains(" ") &&
            host.substringAfterLast(".").length >= 2
    }

    fun isValid(contacts: SupportContacts): Boolean =
        isValidEmail(contacts.email) &&
            isValidWhatsapp(contacts.whatsapp) &&
            isValidSite(contacts.site)
}
