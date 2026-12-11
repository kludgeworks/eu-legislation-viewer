// SPDX-License-Identifier: MIT
@file:JvmName("LegalTextFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId
import org.jetbrains.compose.web.composeHtmlToString
import org.jetbrains.compose.web.dom.Text

/** Renders [element] as the legal text writes it. */
public fun legalText(element: Element): String = html(element)

/** Renders the children of [element], each as a child of [element]: a row that is only in a parent. */
public fun legalChildren(element: Element): String = composeHtmlToString(hydratable = false) { LegalChildren(element) }

/**
 * Renders [element] as [row], a [Rows.Row], says, whatever its name. It takes [row] as Any: Rows is
 * private to its package, which a public function cannot name.
 */
public fun row(
    row: Any,
    element: Element,
): String = composeHtmlToString(hydratable = false) { RowElement(row as Rows.Row, element) }

/**
 * Renders [element] with an override for the occurrences with the eId [eId]: it writes "instead",
 * then each child of the occurrence as it is.
 */
public fun overridden(
    element: Element,
    eId: String,
): String =
    composeHtmlToString(hydratable = false) {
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
    composeHtmlToString(hydratable = false) {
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
    composeHtmlToString(hydratable = false) {
        val itself: OccurrenceOverride = { occurrence, asIs -> asIs(occurrence) }
        CompositionLocalProvider(LocalOccurrenceOverrides provides mapOf(eId to itself)) {
            LegalText(element)
        }
    }

/** Returns what the ambient values are with no provider: whether deleted, and the bound images. */
public fun ambientDefaults(): String =
    composeHtmlToString(hydratable = false) {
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

/** Renders [element] with the given text's registered images and version. */
public fun withImages(
    element: Element,
    text: TextId,
    files: Set<String>,
    version: String?,
): String =
    composeHtmlToString(hydratable = false) {
        CompositionLocalProvider(LocalImageBinding provides ImageBinding(text, files, version)) {
            LegalText(element)
        }
    }

/** Returns the paths whose own composables are available through the dispatch. */
public fun ported(): Set<String> =
    ownElements.values
        .filterIsInstance<Ported>()
        .mapTo(mutableSetOf()) { it.path }

/** Renders the publication data as an Official Journal header. */
public fun journal(header: JournalHeader): String =
    composeHtmlToString(hydratable = false) {
        OfficialJournalHeader(header)
    }
