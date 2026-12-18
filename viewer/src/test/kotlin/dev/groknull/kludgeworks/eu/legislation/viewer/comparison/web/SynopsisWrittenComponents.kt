// SPDX-License-Identifier: MIT
@file:JvmName("SynopsisWrittenComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ComparedView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Fold
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SynopsisLedger
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.WholeTextView
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalTextScope
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

/** No image on either side, as `LegalImages.none()` gives: images are written as spans. */
private val NO_IMAGES = ImageBindings(null, null)

public fun synopsis(
    words: Words,
    view: ComparedView,
    ledger: SynopsisLedger,
): String = written(words) { Synopsis(view, ledger) }

public fun neighbour(
    words: Words,
    occurrence: Difference.Sibling,
    element: Element,
    history: SidenoteView.History?,
): String = written(words) { Neighbour(occurrence, element, history) }

public fun ledgerFold(
    words: Words,
    fold: Fold,
    same: String,
): String = written(words) { LedgerFold(fold, same) }

public fun whole(
    words: Words,
    view: ComparedView,
    text: WholeTextView,
): String = written(words) { Whole(view, text, NO_IMAGES) }

private fun written(
    words: Words,
    content: @Composable () -> Unit,
): String = render(words) { LegalTextScope(NO_IMAGES, content = content) }
