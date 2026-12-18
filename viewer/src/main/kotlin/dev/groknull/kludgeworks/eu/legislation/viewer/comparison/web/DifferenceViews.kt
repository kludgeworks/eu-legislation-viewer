// SPDX-License-Identifier: MIT
@file:JvmName("DifferenceViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteFragmentText

/** Returns the outline of an annex inserted whole, as the fragment that its box loads. */
public fun annexOutline(
    words: Words,
    entries: List<Outline.Entry>,
    page: CompareAddress,
): String = siteFragmentText(words) { AnnexOutline(entries, page) }
