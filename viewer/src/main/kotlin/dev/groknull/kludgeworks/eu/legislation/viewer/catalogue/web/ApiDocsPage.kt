// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.DeferredScript
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ModuleScript
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Text

/**
 * Shows the documentation of the API for people, on one page: how the API answers, each resource
 * with its members and links, and each problem type. js/examples.js turns each example card into
 * tabs and colours it with highlight.js.
 */
@Composable
internal fun ApiDocsPage(
    frame: Frame,
    resources: List<ApiDocSection>,
    problems: List<ApiDocSection>,
    examples: ApiExamples,
) {
    val assets = frame.assets()
    DeferredScript(assets.highlight())
    DeferredScript(assets.highlightHttp())
    ModuleScript(assets.examples())
    Div({ classes("api-docs") }) {
        H1({ classes("title") }) { Say("api.heading") }
        ApiLead()
        Section({ id("conventions") }) {
            H2({ classes("part") }) { Say("api.conventions") }
            Conventions(examples)
        }
        Section({ id("resources") }) {
            H2({ classes("part") }) { Say("api.resources") }
            ResourcesLead()
            resources.forEach { DocSection(it, examples, "resource") }
        }
        Section({ id("problems") }) {
            H2({ classes("part") }) { Say("api.problems") }
            problems.forEach { DocSection(it, examples, "resource", "mono") }
        }
    }
}

@Composable
private fun DocSection(
    section: ApiDocSection,
    examples: ApiExamples,
    vararg headingClasses: String,
) {
    Section({ id(section.id) }) {
        H3({ classes(*headingClasses) }) { Text(section.title) }
        section.content(examples)
    }
}
