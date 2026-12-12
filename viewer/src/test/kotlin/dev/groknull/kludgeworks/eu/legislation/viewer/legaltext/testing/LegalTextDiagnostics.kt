// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.testing

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ByRow
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBinding
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.KEY
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.Ported
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.dispatchCacheSize
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.how
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.legalAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.legalTextContent
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ownElements
import org.jetbrains.compose.web.composeHtmlToString

/**
 * Returns how the element [name] is written in [parent] (none for null): `row`, `composable`, or
 * `unknown`.
 */
public fun dispatch(
    parent: String?,
    name: String,
): String =
    when (val how = how(parent, name)) {
        is ByRow -> "row"
        is Ported -> "composable"
        null -> "unknown"
    }

/** Returns the paths of the elements with logic: each has its own composable. */
public fun ownPaths(): Set<String> = ownElements.keys

/** Returns the paths whose own composables are available through the dispatch. */
public fun ported(): Set<String> =
    ownElements.values
        .filterIsInstance<Ported>()
        .mapTo(mutableSetOf()) { it.path }

/** Renders the stored-text entry point with the requested validation mode. */
@JvmOverloads
public fun renderLegalText(
    elements: List<Element>,
    images: ImageBinding?,
    validateStrictly: Boolean = true,
): String =
    composeHtmlToString(
        hydratable = false,
        key = KEY,
        validateStrictly = validateStrictly,
        content = legalTextContent(elements, images),
    )

/** Applies the legal-text address policy directly. */
public fun address(value: String): String = legalAddress(value)

/** Returns the dispatch cache size. */
public fun cachedDispatches(): Int = dispatchCacheSize()
