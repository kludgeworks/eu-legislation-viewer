// SPDX-License-Identifier: MIT
@file:JvmName("LegalTextViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.composeHtmlToString
import org.jetbrains.compose.web.dom.TagElement
import java.util.IdentityHashMap

/** The key of the renderer's storage, which each render of a legal text reuses. */
internal const val KEY = "legal-text"

/** The key of the renderer's storage for the pieces of a legal text that a page fills. */
private const val PIECES_KEY = "legal-text-pieces"

/** Returns [element] and everything in it as HTML, with no marker of hydration. */
public fun html(element: Element): String = html(listOf(element), images = null)

/** Renders [elements] in order with the images of their text. */
public fun html(
    elements: List<Element>,
    images: ImageBinding?,
): String = composeHtmlToString(hydratable = false, key = KEY, content = legalTextContent(elements, images))

/** Provides the content shared by stored-text rendering and validation tests. */
internal fun legalTextContent(
    elements: List<Element>,
    images: ImageBinding?,
): @Composable () -> Unit =
    {
        CompositionLocalProvider(LocalImageBinding provides images) {
            elements.forEach { LegalText(it) }
        }
    }

/** A part of a legal text that a page fills: the HTML as it is, or the place of an occurrence that the page writes. */
public sealed interface LegalPiece {
    /** The [html] of a part of the legal text, as it is. */
    public class Html(
        public val html: String,
    ) : LegalPiece

    /** The place of an [occurrence] that the page writes. It is [deleted] if it is in a deletion of a comparison. */
    public class Hole(
        public val occurrence: Element,
        public val deleted: Boolean,
    ) : LegalPiece
}

/** The name of the element that marks a hole. A legal text has no element with this name. */
private const val HOLE = "legal-text-hole"

/** The markup of a hole, as the renderer writes it: its index, and whether it is deleted. */
private val holeMarkup = Regex("<$HOLE data-hole=\"(\\d+)\"( data-deleted(?:=\"\")?)?></$HOLE>")

/**
 * Returns [element] and everything in it as pieces: the HTML, with a hole for each occurrence whose
 * eId is in [holes]. With [asIs], [element] itself is written as it is, but its descendants can be
 * holes. [images] are the images of the text, and [deletedImages] those of the deleted parts.
 */
public fun pieces(
    element: Element,
    images: ImageBinding?,
    deletedImages: ImageBinding?,
    holes: Set<String>,
    asIs: Boolean,
): List<LegalPiece> {
    val indexes = IdentityHashMap<Element, Int>()
    val occurrences = ArrayList<Element>()
    if (holes.isNotEmpty()) indexed(element, holes, asIs, indexes, occurrences)
    val hole: OccurrenceOverride = { occurrence, _ -> Hole(indexes.getValue(occurrence)) }
    val overrides = HashMap<String, OccurrenceOverride>()
    for (occurrence in occurrences) occurrence.attribute("eId")?.let { overrides[it] = hole }
    val html =
        composeHtmlToString(hydratable = false, key = PIECES_KEY) {
            CompositionLocalProvider(
                LocalImageBinding provides images,
                LocalDeletedImageBinding provides deletedImages,
                LocalOccurrenceOverrides provides overrides,
            ) {
                if (asIs) AsIs(element, parent = null) else LegalText(element)
            }
        }
    return split(html, occurrences)
}

/**
 * Gives an index to each occurrence that this call writes as a hole, in the order of the text: an
 * occurrence in [element] whose eId is in [holes]. It does not look into a hole, because the page
 * writes what is in it. With [asIs], [element] itself is no hole. Thus each call looks only at the
 * part of the text that it writes, and a page that fills each hole reads the text one time.
 */
private fun indexed(
    element: Element,
    holes: Set<String>,
    asIs: Boolean,
    indexes: IdentityHashMap<Element, Int>,
    occurrences: MutableList<Element>,
) {
    val eId = if (element.name() == "occurrence") element.attribute("eId") else null
    if (!asIs && eId != null && eId in holes) {
        indexes[element] = occurrences.size
        occurrences.add(element)
        return
    }
    for (child in element.children()) {
        indexed(child, holes, false, indexes, occurrences)
    }
}

/** Writes the hole of the occurrence with the index [index]. */
@Composable
private fun Hole(index: Int) {
    val deleted = LocalDeleted.current
    TagElement<HTMLElement>(HOLE, {
        attr("data-hole", index.toString())
        if (deleted) attr("data-deleted", "")
    }, null)
}

/** Splits [html] at its holes, in order. It leaves out an empty piece of HTML. */
private fun split(
    html: String,
    occurrences: List<Element>,
): List<LegalPiece> {
    val pieces = ArrayList<LegalPiece>()
    var start = 0
    for (match in holeMarkup.findAll(html)) {
        if (match.range.first > start) pieces.add(LegalPiece.Html(html.substring(start, match.range.first)))
        pieces.add(LegalPiece.Hole(occurrences[match.groupValues[1].toInt()], match.groupValues[2].isNotEmpty()))
        start = match.range.last + 1
    }
    if (start < html.length) pieces.add(LegalPiece.Html(html.substring(start)))
    return pieces
}
