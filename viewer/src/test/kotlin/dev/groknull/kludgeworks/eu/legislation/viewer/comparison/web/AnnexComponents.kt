// SPDX-License-Identifier: MIT
@file:JvmName("AnnexComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

public fun annexFold(
    words: Words,
    shown: DifferencesView.Shown,
    page: CompareAddress,
): String = render(words) { AnnexFold(shown, page) }

public fun annexOutline(
    words: Words,
    entries: List<Outline.Entry>,
    page: CompareAddress,
): String = render(words) { AnnexOutline(entries, page) }
