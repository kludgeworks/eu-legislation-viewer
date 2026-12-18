// SPDX-License-Identifier: MIT
@file:JvmName("DifferenceViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalTextScope
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteFragmentText

/** Returns the outline of an annex inserted whole, as the fragment that its box loads. */
public fun annexOutline(
    words: Words,
    entries: List<Outline.Entry>,
    page: CompareAddress,
): String = siteFragmentText(words) { AnnexOutline(entries, page) }

/** Returns the differences at one place of a comparison, with the [lead] line if one is given. */
public fun place(
    words: Words,
    shown: List<DifferencesView.Shown>,
    page: CompareAddress,
    lead: Message?,
    images: ImageBindings,
): String = siteFragmentText(words) { LegalTextScope(images) { Place(shown, page, lead) } }

/** Returns the wording of one provision on the two days of a comparison, side by side. */
public fun sides(
    words: Words,
    shown: List<DifferencesView.Shown>,
    page: CompareAddress,
    images: ImageBindings,
): String = siteFragmentText(words) { LegalTextScope(images) { Sides(shown, page) } }
