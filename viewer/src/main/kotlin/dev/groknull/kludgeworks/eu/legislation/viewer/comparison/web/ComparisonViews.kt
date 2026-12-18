// SPDX-License-Identifier: MIT
@file:JvmName("ComparisonViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.NeighbourView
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
