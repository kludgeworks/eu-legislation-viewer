// SPDX-License-Identifier: MIT
@file:JvmName("DifferencesWrittenComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ComparedView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalElement
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalTextScope
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

public fun difference(
    words: Words,
    shown: Shown,
    sidenote: SidenoteView?,
    page: CompareAddress,
    occurrence: Element,
): String = written(words) { Difference(shown, sidenote, null, page) { LegalElement(occurrence) } }

public fun differences(
    words: Words,
    view: ComparedView,
    occurrences: String,
): String = written(words) { Differences(view, occurrences) }

public fun place(
    words: Words,
    shown: List<Shown>,
    page: CompareAddress,
    lead: Message?,
): String = written(words) { Place(shown, page, lead) }

public fun sides(
    words: Words,
    shown: List<Shown>,
    page: CompareAddress,
): String = written(words) { Sides(shown, page) }

private fun written(
    words: Words,
    content: @Composable () -> Unit,
): String = render(words) { LegalTextScope(ImageBindings(null, null), content = content) }
