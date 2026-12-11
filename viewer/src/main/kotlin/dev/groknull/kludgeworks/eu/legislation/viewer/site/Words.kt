// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The words of the viewer in the language of the reader. Only the entry point of a document or of a
 * fragment provides them. They do not change in a render, so the local is static.
 */
public val LocalWords =
    staticCompositionLocalOf<Words> { error("No words: render in a document or in a fragment of the site") }
