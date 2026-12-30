// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.core

import java.net.IDN
import java.net.URI
import java.net.URISyntaxException
import java.text.Normalizer
import java.util.Locale

/** Names for web rules. Never keep a URL, user info, path, query or fragment. */
object Domains {
    private val label = Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
    private val tld = Regex("[a-z]{2,63}|xn--[a-z0-9-]+")

    fun normalize(raw: String): String? {
        val input = raw.trim()
        val address = when {
            input.startsWith("https://", ignoreCase = true) ||
                input.startsWith("http://", ignoreCase = true) ||
                input.startsWith("//") -> input
            else -> "//$input"
        }
        val authority = try {
            URI(address).rawAuthority
        } catch (_: URISyntaxException) {
            null
        } ?: return null
        if ('@' in authority || '%' in authority) return null
        val host = authority.substringBefore(':')
        if (host != authority) {
            val port = authority.substringAfter(':')
            if (port.any { it !in '0'..'9' } || (port.toIntOrNull() ?: 0) !in 1..65535) return null
        }
        return asciiHost(host)
    }

    private fun asciiHost(host: String): String? {
        if (host.length !in 1..1024) return null
        val name = host.lowercase(Locale.ROOT)
            .replace('。', '.').replace('．', '.').replace('｡', '.')
            .removeSuffix(".")
        val ascii = try {
            IDN.toASCII(name, IDN.USE_STD3_ASCII_RULES)
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (ascii.length !in 4..253 || '.' !in ascii || !tld.matches(ascii.substringAfterLast('.'))) {
            return null
        }
        val source = name.split('.')
        val labels = ascii.split('.')
        if (labels.size != source.size) return null
        for ((i, part) in labels.withIndex()) {
            if (!label.matches(part)) return null
            // Legacy IDNA may silently merge distinct web hosts. Reject lossy
            // conversions instead of redirecting a rule to the ASCII lookalike.
            if (part != source[i]) {
                if (IDN.toUnicode(part) != Normalizer.normalize(source[i], Normalizer.Form.NFC)) return null
            } else if (part.startsWith("xn--") && IDN.toUnicode(part) == part) return null
        }
        return ascii
    }

    fun matches(host: String, domain: String): Boolean {
        val actual = asciiHost(host) ?: return false
        val selected = asciiHost(domain) ?: return false
        return actual == selected || actual.endsWith(".$selected")
    }
}
