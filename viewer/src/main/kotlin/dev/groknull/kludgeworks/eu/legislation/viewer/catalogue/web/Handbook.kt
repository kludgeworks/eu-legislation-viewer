// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents
import dev.groknull.kludgeworks.eu.legislation.viewer.site.PageContents
import org.jetbrains.compose.web.dom.Article
import org.jetbrains.compose.web.dom.Div

/** Places the contents of a reference page beside its article. */
@Composable
internal fun Handbook(
    contents: HandbookContents,
    content: @Composable () -> Unit,
) {
    Div({ classes("handbook-page") }) {
        PageContents({ classes("beside") }) { HandbookContents(contents) }
        Article({ classes("reference") }) { content() }
    }
}
