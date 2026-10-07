/*
 * Copyright (c) 2026 mittwerk
 *
 * This program is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software Foundation,
 * either version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.
 * If not, see <https://www.gnu.org/licenses/>.
 */

package dev.taureg.cathode.core.common

import java.net.URI

object UrlUtils {

    private val SCHEME_REGEX = Regex("^(https?://)", RegexOption.IGNORE_CASE)

    /**
     * Normalizes a PeerTube instance URL:
     * - Trims leading and trailing whitespace.
     * - Removes trailing slashes.
     * - Strips protocol-relative slashes (`//`).
     * - Normalizes existing schemes to lowercase.
     * - Defaults to `http://` for .onion / .i2p, and `https://` for clearnet domains when scheme is omitted.
     */
    fun normalizeInstanceUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""

        val schemeMatch = SCHEME_REGEX.find(trimmed)
        if (schemeMatch == null) {
            val lower = trimmed.lowercase()
            if (trimmed.contains("://") ||
                lower.startsWith("javascript:") ||
                lower.startsWith("file:") ||
                lower.startsWith("data:") ||
                lower.startsWith("content:")
            ) {
                return ""
            }
        }

        val rawWithoutScheme = if (schemeMatch != null) {
            trimmed.substring(schemeMatch.range.last + 1)
        } else {
            trimmed
        }.removePrefix("//")

        if (rawWithoutScheme.isEmpty()) return ""

        val hostSegment = rawWithoutScheme.substringBefore("/").substringBefore("?").substringBefore("#")
        val withoutUserInfo = hostSegment.substringAfterLast("@")
        val hostPart = if (withoutUserInfo.startsWith("[")) {
            withoutUserInfo.substringBefore("]") + "]"
        } else {
            withoutUserInfo.substringBefore(":")
        }
        val isDarknet = hostPart.endsWith(".onion", ignoreCase = true) ||
                hostPart.endsWith(".i2p", ignoreCase = true)

        val finalScheme = when {
            schemeMatch != null -> schemeMatch.value.lowercase()
            isDarknet -> AppConstants.HTTP_PREFIX
            else -> AppConstants.HTTPS_PREFIX
        }

        return "$finalScheme$rawWithoutScheme".trimEnd('/')
    }

    /**
     * Resolves a media path (thumbnail, avatar, stream) to an absolute URL:
     * - Returns null if the path is null or blank.
     * - Preserves already absolute URLs (http://, https://).
     * - Adapts protocol-relative URLs (//) to the scheme of baseUrl (defaults to https:).
     * - Prepends the provided baseUrl (or AppConstants.BASE_URL) to relative paths.
     */
    fun formatMediaUrl(
        path: String?,
        baseUrl: String? = null,
    ): String? {
        if (path.isNullOrBlank()) return null

        val trimmedPath = path.trim()
        if (trimmedPath.startsWith("http://", ignoreCase = true) ||
            trimmedPath.startsWith("https://", ignoreCase = true)
        ) {
            return trimmedPath
        }

        val effectiveBase = baseUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
            ?: AppConstants.BASE_URL.trimEnd('/')

        if (trimmedPath.startsWith("//")) {
            val scheme =
                if (effectiveBase.startsWith("http://", ignoreCase = true)) "http:" else "https:"
            return "$scheme$trimmedPath"
        }

        val cleanPath = if (trimmedPath.startsWith("/")) trimmedPath else "/$trimmedPath"
        return "$effectiveBase$cleanPath"
    }

    /**
     * Validates whether [input] normalizes to a well-formed HTTP/HTTPS instance URL.
     */
    fun isValidInstanceUrl(input: String): Boolean {
        val normalized = normalizeInstanceUrl(input)
        if (normalized.isBlank() || normalized.any { it.isWhitespace() || it.isISOControl() }) {
            return false
        }
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return false
        if (host.any { it.isWhitespace() || it.isISOControl() }) return false
        if (uri.port != -1 && uri.port !in 1..65535) return false

        val isIpOrLocalOrDarknet =
            host.equals("localhost", ignoreCase = true) ||
                host.endsWith(".onion", ignoreCase = true) ||
                host.endsWith(".i2p", ignoreCase = true) ||
                (host.startsWith("[") && host.endsWith("]"))
        val hasValidDomainDots =
            host.contains('.') &&
                !host.startsWith('.') &&
                !host.endsWith('.') &&
                !host.contains("..")
        return isIpOrLocalOrDarknet || hasValidDomainDots
    }
}
