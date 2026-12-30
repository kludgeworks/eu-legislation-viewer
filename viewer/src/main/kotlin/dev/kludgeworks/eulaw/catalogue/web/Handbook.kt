// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue.web

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.catalogue.web.view.HandbookContents
import dev.kludgeworks.eulaw.site.PageContents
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
