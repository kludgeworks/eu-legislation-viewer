// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Template
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLive
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.I
import org.jetbrains.compose.web.dom.P

private const val SHORT_LINE = "line short"
private const val LINE = "line"
private const val BLOCK = "block"

private val plainLines = listOf(SHORT_LINE, LINE, SHORT_LINE, LINE, SHORT_LINE, LINE, SHORT_LINE, LINE)

@Composable
internal fun Skeletons() {
    P({
        classes("page-status", "visually-hidden")
        role("status")
        ariaLive("polite")
    }) {}
    Skeleton("read", null, plainLines)
    Skeleton("differences", "noted", listOf(SHORT_LINE, BLOCK, LINE, SHORT_LINE, BLOCK, LINE, SHORT_LINE, BLOCK))
    Skeleton("whole", "noted", listOf(SHORT_LINE, LINE, BLOCK, SHORT_LINE, LINE, SHORT_LINE, BLOCK, LINE))
    Skeleton("synopsis", "rows", plainLines)
}

@Composable
private fun Skeleton(
    view: String,
    shape: String?,
    parts: List<String>,
) {
    Template(attrs = { id("skeleton-$view") }) {
        Div({
            classes("skeleton-over")
            ariaHidden()
        }) {
            Div({
                classes("skeleton")
                data("placed", "over")
                shape?.let { data("shape", it) }
            }) {
                for (part in parts) {
                    when (part) {
                        BLOCK -> B({ classes("block") }) {}
                        SHORT_LINE -> I({ classes("line", "short") }) {}
                        else -> I({ classes("line") }) {}
                    }
                }
            }
        }
    }
}
