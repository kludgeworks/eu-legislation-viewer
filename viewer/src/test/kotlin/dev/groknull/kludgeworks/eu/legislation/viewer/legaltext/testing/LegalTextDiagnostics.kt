// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.testing

import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ByRow
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBinding
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.KEY
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalText
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LocalDeleted
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LocalImageBinding
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LocalOccurrenceOverrides
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.NotPorted
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.OccurrenceOverride
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.Ported
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.dispatchCacheSize
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.how
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.legalAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.legalTextContent
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ownElements
import org.jetbrains.compose.web.composeHtmlToString
import org.jetbrains.compose.web.dom.Text

/**
 * Renders [element] with an override for the occurrences with the eId [eId]: it writes "instead",
 * then each child of the occurrence as it is.
 */
public fun overridden(
    element: Element,
    eId: String,
): String =
    composeHtmlToString(hydratable = false, validateStrictly = true) {
        val instead: OccurrenceOverride = { occurrence, asIs ->
            Text("instead ")
            occurrence.children().forEach { asIs(it) }
        }
        CompositionLocalProvider(LocalOccurrenceOverrides provides mapOf(eId to instead)) {
            LegalText(element)
        }
    }

/**
 * Renders [element] in a deleted subtree with images bound to [text], then whether the subtree is
 * deleted and the text of its images, as the legal text reads them there.
 */
public fun inDeletedSubtree(
    element: Element,
    text: TextId,
): String =
    composeHtmlToString(hydratable = false, validateStrictly = true) {
        CompositionLocalProvider(
            LocalDeleted provides true,
            LocalImageBinding provides ImageBinding(text, setOf("image.png"), "v1"),
        ) {
            LegalText(element)
            val deleted = LocalDeleted.current
            val images = LocalImageBinding.current
            Text(" deleted=$deleted images=${images?.text?.value()}")
        }
    }

/**
 * Renders [element] with an override for the occurrences with the eId [eId] that writes the
 * occurrence itself as it is.
 */
public fun asIs(
    element: Element,
    eId: String,
): String =
    composeHtmlToString(hydratable = false, validateStrictly = true) {
        val itself: OccurrenceOverride = { occurrence, asIs -> asIs(occurrence) }
        CompositionLocalProvider(LocalOccurrenceOverrides provides mapOf(eId to itself)) {
            LegalText(element)
        }
    }

/** Returns what the ambient values are with no provider: whether deleted, and the bound images. */
public fun ambientDefaults(): String =
    composeHtmlToString(hydratable = false, validateStrictly = true) {
        val deleted = LocalDeleted.current
        val images = LocalImageBinding.current
        Text(" deleted=$deleted images=$images")
    }

/**
 * Returns how the element [name] is written in [parent] (none for null): `row`, `composable`,
 * `not ported yet (L1b)`, or `unknown`.
 */
public fun dispatch(
    parent: String?,
    name: String,
): String =
    when (val how = how(parent, name)) {
        is ByRow -> "row"
        is Ported -> "composable"
        is NotPorted -> "not ported yet (${how.unit})"
        null -> "unknown"
    }

/** Returns the paths of the elements with logic that are not ported yet, each with its unit. */
public fun notPorted(): Map<String, String> =
    ownElements.values
        .filterIsInstance<NotPorted>()
        .associate { it.path to it.unit }

/** Returns the paths of the elements with logic: each has a jte template today. */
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

/** Replays the outer occurrence while replacing the nested occurrence. */
public fun nestedOverride(
    element: Element,
    outer: String,
    inner: String,
): String =
    composeHtmlToString(hydratable = false, validateStrictly = true) {
        val replay: OccurrenceOverride = { occurrence, asIs -> asIs(occurrence) }
        val replace: OccurrenceOverride = { _, _ -> Text("nested replacement") }
        CompositionLocalProvider(LocalOccurrenceOverrides provides mapOf(outer to replay, inner to replace)) {
            LegalText(element)
        }
    }
