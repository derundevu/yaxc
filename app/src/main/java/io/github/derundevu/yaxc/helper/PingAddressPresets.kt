package io.github.derundevu.yaxc.helper

import java.net.URI

object PingAddressPresets {
    const val DEFAULT_URL = "https://connectivitycheck.gstatic.com/generate_204"
    private const val CLOUDFLARE_URL = "https://cp.cloudflare.com/generate_204"

    data class Preset(val id: String, val provider: String, val url: String)

    val popular: List<Preset> = listOf(
        Preset("google-connectivity", "Google", DEFAULT_URL),
        Preset("google", "Google", "https://www.google.com/generate_204"),
        Preset("cloudflare", "Cloudflare", CLOUDFLARE_URL),
        Preset("apple", "Apple", "https://captive.apple.com/hotspot-detect.html"),
        Preset("mozilla", "Mozilla", "https://detectportal.firefox.com/success.txt"),
    )

    fun matching(address: String): Preset? {
        val trimmed = address.trim()
        return popular.firstOrNull { it.url == trimmed }
    }

    fun fallbackFor(primary: URI): String {
        val host = primary.host?.trimEnd('.') ?: return CLOUDFLARE_URL
        return if (host.isDomain("cloudflare.com") || host.isDomain("cloudflare-dns.com")) {
            DEFAULT_URL
        } else {
            CLOUDFLARE_URL
        }
    }

    private fun String.isDomain(domain: String): Boolean =
        equals(domain, ignoreCase = true) || endsWith(".$domain", ignoreCase = true)
}
