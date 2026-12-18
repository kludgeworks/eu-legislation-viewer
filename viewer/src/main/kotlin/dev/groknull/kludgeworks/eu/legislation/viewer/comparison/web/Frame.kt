// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ComparedView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ActOutline
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Nav

/**
 * Writes the frame of a view of a comparison. The outline of the later text is beside the view,
 * with a count of differences for each occurrence. In the view, the pieces that the sidenotes
 * repeat come first, then the controls, then the [content] of the view. The view has the [code]
 * of the view in data-view, for example `whole`.
 */
@Composable
internal fun ComparedFrame(
    view: ComparedView,
    code: String,
    content: @Composable () -> Unit,
) {
    val total = view.total()
    Div(attrs = { classes("outlined") }) {
        ActOutline {
            val label = said("outline.label")
            Nav(attrs = {
                classes("outline", "counted")
                ariaLabel(label)
            }) {
                OutlineHead(total)
                OutlineRail(view.outline(), total)
                ComparisonOutline(view.outline().entries())
            }
        }
        Div(attrs = {
            classes("differences")
            data("view", code)
        }) {
            SidenotePiecesTemplate(view.pieces())
            Controls(view.differences(), view.views(), view.legend())
            content()
        }
    }
}
