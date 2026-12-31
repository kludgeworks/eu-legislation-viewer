// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.AttributeName.AMENDING_ACT
import dev.kludgeworks.eulaw.content.ChoiceName
import dev.kludgeworks.eulaw.content.Element
import dev.kludgeworks.eulaw.content.ElementName.DELETED
import dev.kludgeworks.eulaw.content.ElementName.FIGURE
import dev.kludgeworks.eulaw.content.ElementName.FOOTNOTE
import dev.kludgeworks.eulaw.content.ElementName.FOOTNOTES
import dev.kludgeworks.eulaw.content.ElementName.FOOTNOTE_REF
import dev.kludgeworks.eulaw.content.ElementName.IMG
import dev.kludgeworks.eulaw.content.ElementName.LEGAL_TEXT
import dev.kludgeworks.eulaw.content.ElementName.LIST
import dev.kludgeworks.eulaw.content.ElementName.NUM
import dev.kludgeworks.eulaw.content.ElementName.NUMBER
import dev.kludgeworks.eulaw.content.ElementName.OCCURRENCE
import dev.kludgeworks.eulaw.content.ElementName.QUOTE
import dev.kludgeworks.eulaw.content.ElementName.ROW_GROUP
import dev.kludgeworks.eulaw.content.ElementName.TABLE
import dev.kludgeworks.eulaw.content.ElementName.TAG
import dev.kludgeworks.eulaw.content.ElementName.TD
import dev.kludgeworks.eulaw.content.Mark
import dev.kludgeworks.eulaw.content.Name
import dev.kludgeworks.eulaw.legaltext.Rows.Place
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

/** How to write an element. */
internal sealed interface How

/** Writes an element according to [row]. */
internal class ByRow(
    val row: Rows.Row,
) : How

/** Uses [content] to write the element at [place]. */
internal class OwnElement(
    val place: Place,
    val content: @Composable (Element) -> Unit,
) : How {
    constructor(name: Name, content: @Composable (Element) -> Unit) : this(Place(null, name), content)
}

/** The elements that have logic, each with its composable. */
internal val ownElements: Map<Place, OwnElement> =
    register(
        OwnElement(LEGAL_TEXT) { LegalArticle(it) },
        // Occurrences and lists
        OwnElement(OCCURRENCE) { Occurrence(it) },
        OwnElement(LIST) { LegalList(it) },
        // Running text
        OwnElement(NUMBER) { LegalNumber(it) },
        OwnElement(QUOTE) { LegalQuote(it) },
        OwnElement(TAG) { AmendmentTag(it.attribute(AMENDING_ACT), it.written(ChoiceName.MODIFICATION)?.value()) },
        OwnElement(FOOTNOTE_REF) { FootnoteRef(it) },
        OwnElement(FOOTNOTE) { Footnote(it) },
        // Tables and images
        OwnElement(TABLE) { LegalTable(it) },
        OwnElement(TD) { TableCell(it) },
        OwnElement(ROW_GROUP) { RowGroup(it) },
        OwnElement(Place(ROW_GROUP, NUM)) { RowGroupNum(it) },
        OwnElement(FIGURE) { LegalFigure(it) },
        OwnElement(IMG) { LegalImage(it) },
        // Deletions: what a consolidation keeps, and what a comparison shows
        OwnElement(DELETED) { KeptDeletion(it) },
        OwnElement(Place(FOOTNOTES, DELETED)) { DeletedFootnotes(it) },
        OwnElement(Mark.DEL) { DiffDeletion(it) },
    )

/** Registers the composables by place and checks for conflicts when the registry initializes. */
private fun register(vararg elements: OwnElement): Map<Place, OwnElement> =
    buildMap {
        for (element in elements) {
            check(Rows.of(element.place) == null) { "A row and a composable for ${element.place}" }
            check(put(element.place, element) == null) { "Two composables for ${element.place}" }
        }
    }

private val chosen = ConcurrentHashMap<Place, Optional<How>>()

/** Looks up [name] in [parent] first, then by name alone. Keeps the result, even if absent. */
internal fun how(
    parent: Name?,
    name: Name,
): How? =
    chosen
        .computeIfAbsent(Place(parent, name)) { place ->
            Optional.ofNullable(at(place) ?: at(Place(null, name)))
        }.orElse(null)

private fun at(place: Place): How? = Rows.of(place)?.let(::ByRow) ?: ownElements[place]
