// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

/** The title in the head and its language when it differs from the rest of the page. */
public data class SiteTitle(
    val text: String,
    val language: String? = null,
)
