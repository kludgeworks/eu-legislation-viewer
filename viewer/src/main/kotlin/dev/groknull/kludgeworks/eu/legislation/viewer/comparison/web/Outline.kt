// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Details
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Summary
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.I
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

/**
 * Writes one level of the later text's outline in a comparison. [OutlineView] supplies the data.
 * Each occurrence shows its count of differences and links to its first difference. An occurrence
 * with occurrences below it is a details element, open if the occurrence has differences. A bar
 * shows the share of the differences of each occurrence that has any, down to the point. The
 * differences in the points of an occurrence are rows one level below it.
 */
@Composable
internal fun ComparisonOutline(entries: List<OutlineView.Branch>) {
    Ul(attrs = { classes("entries") }) {
        for (entry in entries) {
            val has = entry.count() > 0
            Li(attrs = {
                classes("entry")
                if (entry.entries().isNotEmpty()) classes("branch")
            }) {
                A(attrs = {
                    entry.href()?.let { attr("href", it) }
                    classes("goto")
                    if (has) classes("has")
                }) {
                    Span(attrs = { classes("label") }) { Text(entry.label()) }
                    if (has) {
                        Span(attrs = { classes("bar") }) {
                            I(attrs = {
                                classes("fill")
                                attr("style", entry.barStyle())
                            })
                        }
                    } else {
                        Span()
                    }
                    Span(attrs = { classes("n") }) {
                        if (has) Text(entry.count().toString())
                    }
                }
                if (entry.entries().isEmpty()) {
                    OutlineRows(entry)
                } else {
                    // Its summary is only the fold's button: a link in a summary is not reliable
                    // for the keyboard and for screen readers.
                    Details(attrs = {
                        classes("subdivisions")
                        if (has) attr("open", "")
                    }) {
                        Summary(attrs = { classes("toggle") }) {
                            Span(attrs = { classes("visually-hidden") }) {
                                Say(Message.of("outline.subdivisions").with("name", entry.label()))
                            }
                        }
                        OutlineRows(entry)
                        ComparisonOutline(entry.entries())
                    }
                }
            }
        }
    }
}

/**
 * Writes the differences in the points of an occurrence as rows of the outline, one level below
 * the occurrence: the num of the point and the number of the difference. Each row jumps to its
 * difference. An occurrence with no rows writes nothing.
 */
@Composable
private fun OutlineRows(entry: OutlineView.Branch) {
    if (entry.rows().isEmpty()) return
    Ul(attrs = { classes("entries", "rows") }) {
        for (row in entry.rows()) {
            val label = said(row.said())
            Li(attrs = { classes("entry") }) {
                A(attrs = {
                    classes("goto")
                    attr("href", "#difference-${row.number()}")
                    ariaLabel(label)
                }) {
                    Span(attrs = { classes("label") }) { Say(row.label()) }
                    Span()
                    Span(attrs = { classes("n") }) { Text(row.number().toString()) }
                }
            }
        }
    }
}
