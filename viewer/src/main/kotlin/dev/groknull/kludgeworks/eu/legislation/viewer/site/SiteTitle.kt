// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

/** The title of a page in the head, and its [language] when it is not the language of the viewer's words. */
public data class SiteTitle(
    val text: String,
    val language: String? = null,
)
