// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import org.jetbrains.compose.web.attributes.AttrsScope

/** The schemes that an address of the legal text can have. An address with no scheme stays in the viewer. */
private val allowedSchemes = setOf("http", "https", "mailto", "ftp", "tel", "urn")

/**
 * Returns [address] as the law has it, or the empty string if its scheme is not allowed, such as a
 * script or a data address. A browser removes tabs and line breaks from an address and the control
 * characters and spaces at its start, so the scheme is read as a browser reads it.
 */
internal fun legalAddress(address: String): String {
    val seen = address.filterNot { it == '\t' || it == '\n' || it == '\r' }.trimStart { it <= ' ' }
    val colon = seen.indexOf(':')
    val scheme =
        if (colon > 0 && seen[0].isAsciiLetter() && seen.substring(0, colon).all { it.isSchemeCharacter() }) {
            seen.substring(0, colon).lowercase()
        } else {
            null
        }
    return if (scheme == null || scheme in allowedSchemes) address else ""
}

/** Returns whether this character is an ASCII letter. */
private fun Char.isAsciiLetter(): Boolean = this in 'a'..'z' || this in 'A'..'Z'

/** Returns whether this character can follow the first letter of a scheme. */
private fun Char.isSchemeCharacter(): Boolean =
    isAsciiLetter() ||
        this in '0'..'9' || this == '+' || this == '-' || this == '.'

/** The attributes of HTML that hold an address. */
private val ADDRESSES = setOf("href", "src")

/** Writes the attribute [name] with [value]; an `href` or a `src` only with a permitted address. */
internal fun AttrsScope<*>.address(
    name: String,
    value: String,
) {
    if (name !in ADDRESSES) {
        attr(name, value)
    } else {
        legalAddress(value).ifEmpty { null }?.let { attr(name, it) }
    }
}
