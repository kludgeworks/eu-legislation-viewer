// SPDX-License-Identifier: MIT
@file:JvmName("LegalTextFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.testing.renderLegalText
import org.jetbrains.compose.web.composeHtmlToString
import org.jetbrains.compose.web.dom.Text

/** Renders [element] as the legal text writes it. */
public fun legalText(element: Element): String = renderLegalText(listOf(element), images = null)

/** Renders the children of [element], each as a child of [element]: a row that is only in a parent. */
public fun legalChildren(element: Element): String =
    composeHtmlToString(hydratable = false, validateStrictly = true) { LegalChildren(element) }

/**
 * Renders [element] as [row], a [Rows.Row], says, whatever its name. It takes [row] as Any: Rows is
 * private to its package, which a public function cannot name.
 */
public fun row(
    row: Any,
    element: Element,
): String = composeHtmlToString(hydratable = false, validateStrictly = true) { RowElement(row as Rows.Row, element) }

/** Renders [element] with the given text's registered images and version. */
public fun withImages(
    element: Element,
    text: TextId,
    files: Set<String>,
    version: String?,
): String =
    composeHtmlToString(hydratable = false, validateStrictly = true) {
        CompositionLocalProvider(LocalImageBinding provides ImageBinding(text, files, version)) {
            LegalText(element)
        }
    }

/** Renders the publication data as an Official Journal header. */
public fun journal(header: JournalHeader): String =
    composeHtmlToString(hydratable = false, validateStrictly = true) {
        OfficialJournalHeader(header)
    }

/**
 * Renders [element] in a comparison: the deleted parts with the images of [before], the other
 * parts with the images of [after].
 */
public fun inComparison(
    element: Element,
    before: ImageBinding?,
    after: ImageBinding?,
): String =
    composeHtmlToString(hydratable = false, validateStrictly = true) {
        CompositionLocalProvider(
            LocalImageBinding provides after,
            LocalDeletedImageBinding provides before,
        ) {
            LegalText(element)
        }
    }

/** Renders changes in position, recording each sign as it is composed. */
@JvmOverloads
public fun changesInPosition(
    element: Element,
    signs: MutableList<Int>,
    before: ImageBinding? = null,
    after: ImageBinding? = null,
): String =
    composeHtmlToString(hydratable = false, validateStrictly = true) {
        LegalTextWithChanges(element, images = after, deletedImages = before) { number ->
            signs.add(number)
            Text(number.toString())
        }
    }

/** Renders changes in position with the server renderer's slot-storage key and without test-only DOM validation. */
public fun changesInPositionServer(
    element: Element,
    signs: MutableList<Int>,
): String =
    composeHtmlToString(hydratable = false, key = KEY) {
        LegalTextWithChanges(element) { number ->
            signs.add(number)
            Text(number.toString())
        }
    }

/** Renders wording of a change at the provision in the legal text. */
public fun excerpt(element: Element): String =
    composeHtmlToString(hydratable = false, validateStrictly = true) { LegalExcerpt(element, null) }
