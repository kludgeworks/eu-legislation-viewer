// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element

/**
 * Writes [element] and everything in it: its row of [Rows], or its own composable ([OwnElement]).
 * The `legalText` element of a text writes the whole text.
 * Legal text comes from XML, which has no NUL, and a carriage return is written as a character reference.
 *
 * A composable of the legal text adds no wrapper element: it can write siblings, or bare text. This
 * is the one exception to the rule that a component writes one root.
 */
@Composable
public fun LegalText(element: Element) {
    Dispatched(element, parent = null)
}

/**
 * Writes the children of [element] that [filter] keeps, in order, each as a child of [element]. For
 * example, a composable writes the num and the heading of a row group apart from its rows.
 */
@Composable
public fun LegalChildren(
    element: Element,
    filter: (Element) -> Boolean = { true },
) {
    val parent = element.name()
    for (child in element.children()) {
        if (filter(child)) {
            Dispatched(child, parent)
        }
    }
}

/** The name of the element that a page can override by its eId ([LocalOccurrenceOverrides]). */
private const val OCCURRENCE = "occurrence"

/** Writes [element] in [parent]: an occurrence with an override as the override says, else as it is. */
@Composable
internal fun Dispatched(
    element: Element,
    parent: String?,
) {
    val eId = if (element.name() == OCCURRENCE) element.attribute("eId") else null
    val override = if (eId == null) null else LocalOccurrenceOverrides.current[eId]
    if (override == null) {
        AsIs(element, parent)
    } else {
        override(element, asIs)
    }
}

/** Writes an element as it is, with no override, for an override: at the top, as `asIs` of jte. */
private val asIs: @Composable (Element) -> Unit = { element -> AsIs(element, parent = null) }

/** Writes [element] in [parent] with its row or its own composable, with no override. */
@Composable
private fun AsIs(
    element: Element,
    parent: String?,
) {
    when (val how = how(parent, element.name())) {
        is ByRow -> RowElement(how.row, element)
        is Ported -> how.content(element)
        is NotPorted -> throw NotPortedYet(how)
        null -> throw UnknownLegalElement(element.name(), parent)
    }
}

/** An element whose composable is not written yet: unit [NotPorted.unit] ports it. */
internal class NotPortedYet(
    element: NotPorted,
) : UnsupportedOperationException("Not ported yet: ${element.path} (unit ${element.unit})")

/** An element that has no row and no composable: the legal text does not have it. */
internal class UnknownLegalElement(
    name: String,
    parent: String?,
) : IllegalArgumentException(
        "No row and no composable for the legal-text element $name in ${parent ?: "no parent"}",
    )
