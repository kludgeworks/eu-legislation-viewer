// SPDX-License-Identifier: MIT
@file:JvmName("ComparisonViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ComparedView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.NeighbourView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SynopsisLedger
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.WholeTextView
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalTextScope
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteFragmentText

/**
 * Returns the rows of the occurrences of a fold of the Synopsis, as the fragment that the fold
 * loads when the reader opens it. The legal text of the rows has the [images] of the comparison.
 */
public fun neighbours(
    words: Words,
    rows: List<NeighbourView>,
    images: ImageBindings,
): String = siteFragmentText(words) { LegalTextScope(images) { Neighbours(rows) } }

/**
 * Returns the Differences view of a comparison, in its frame. A fold loads its occurrences from
 * [occurrences]. The legal text has the [images] of the comparison.
 */
public fun differences(
    words: Words,
    view: ComparedView,
    occurrences: String,
    images: ImageBindings,
): String = siteFragmentText(words) { LegalTextScope(images) { Differences(view, occurrences) } }

/**
 * Returns the Synopsis view of a comparison, in its frame, with the neighbours, the days and the
 * address of the folds of the [ledger]. The legal text has the [images] of the comparison.
 */
public fun synopsis(
    words: Words,
    view: ComparedView,
    ledger: SynopsisLedger,
    images: ImageBindings,
): String = siteFragmentText(words) { LegalTextScope(images) { Synopsis(view, ledger) } }

/**
 * Returns the Whole text view of a comparison, in its frame: the later text of [text] with each
 * difference where [text] places it. The legal text has the [images] of the comparison.
 */
public fun whole(
    words: Words,
    view: ComparedView,
    text: WholeTextView,
    images: ImageBindings,
): String = siteFragmentText(words) { Whole(view, text, images) }
