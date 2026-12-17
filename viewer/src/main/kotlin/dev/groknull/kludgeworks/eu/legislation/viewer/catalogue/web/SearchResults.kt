// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HomePage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaCurrent
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabelledBy
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Article
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Header
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

@Composable
internal fun SearchResults(results: HomePage.Results) {
    Section(attrs = {
        classes("search-results")
        ariaLabelledBy("results-head")
    }) {
        ResultsHead(results)
        if (results.rows().isEmpty()) P(attrs = { classes("none") }) { Say("search.none") }
        for (row in results.rows()) ResultRow(row)
        if (results.rows().isNotEmpty() || results.previous() != null) Pagination(results)
    }
}

@Composable
private fun ResultsHead(results: HomePage.Results) {
    val label = said("search.filters.label")
    Div(attrs = { classes("head") }) {
        H2(attrs = {
            classes("heading")
            id("results-head")
        }) { Say(results.heading()) }
        Nav(attrs = {
            classes("filters")
            ariaLabel(label)
        }) {
            results.filters().forEachIndexed { index, filter ->
                if (index > 0) Text(" ")
                A(href = filter.href(), attrs = {
                    classes("filter")
                    if (filter.on()) ariaCurrent("page")
                }) { Say(filter.label()) }
            }
        }
    }
}

@Composable
private fun ResultRow(row: HomePage.Row) {
    Article(attrs = { classes("result") }) {
        Header(attrs = { classes("celex") }) {
            Text(row.celex())
            Span(attrs = { classes("kind") }) { Say(row.kind()) }
        }
        Div(attrs = { classes("act") }) {
            val href = row.href()
            val rest = row.rest()
            if (href != null) {
                A(href = href, attrs = { classes("title") }) { Text(row.head()) }
            } else {
                Span(attrs = { classes("title") }) { Text(row.head()) }
            }
            if (rest != null) P(attrs = { classes("rest") }) { Text(rest) }
            row.goes().forEachIndexed { index, go ->
                if (index > 0 || rest == null) Text(" ")
                A(href = go.href(), attrs = { classes("to") }) {
                    Say(go.label())
                    Span(attrs = { ariaHidden() }) { Text(" →") }
                }
            }
        }
    }
}

@Composable
private fun Pagination(results: HomePage.Results) {
    val previous = results.previous()
    val next = results.next()
    Div(attrs = { classes("more") }) {
        Span { Say(results.range()) }
        Text(" ")
        Span(attrs = { classes("pages") }) {
            if (previous != null) {
                A(href = previous.href()) {
                    Span(attrs = { ariaHidden() }) { Text("‹ ") }
                    Say(previous.label())
                }
            }
            if (next != null) {
                if (previous != null) Text(" ")
                A(href = next.href()) {
                    Say(next.label())
                    Span(attrs = { ariaHidden() }) { Text(" ›") }
                }
            }
        }
    }
}
