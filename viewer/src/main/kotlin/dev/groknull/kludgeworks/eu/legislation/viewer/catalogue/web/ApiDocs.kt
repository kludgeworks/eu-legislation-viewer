// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiDocsView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.DeferredScript
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ModuleScript
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Text

/**
 * Writes the documentation of the API: its conventions, then the [resources] and the [problems]
 * that the modules give, each in its order. The scripts of the examples are in the content, so a
 * boosted swap of the content keeps them.
 */
@Composable
internal fun ApiDocs(
    view: ApiDocsView,
    resources: List<ApiDocSection>,
    problems: List<ApiDocSection>,
) {
    val examples = view.examples()
    Handbook(view.contents()) {
        ExampleScripts(view.scripts())
        Div({ classes("api-docs") }) {
            H1({ classes("title") }) { Say("api.heading") }
            apiDocLead.content(examples)
            apiDocConventions.content(examples)
            Section({ id("resources") }) {
                H2({ classes("part") }) { Say("api.resources") }
                apiDocExamplesNote.content(examples)
                resources.forEach { Resource(it, examples) }
            }
            Section({ id("problems") }) {
                H2({ classes("part") }) { Say("api.problems") }
                problems.forEach { Problem(it, examples) }
            }
        }
    }
}

/** Writes the scripts that colour the examples and make tabs of them (`js/examples.js`). */
@Composable
private fun ExampleScripts(scripts: ApiDocsView.Scripts) {
    DeferredScript(scripts.highlight())
    DeferredScript(scripts.highlightHttp())
    ModuleScript(scripts.examples())
}

/** Writes the section of a resource: its title, then what the module writes for it. */
@Composable
private fun Resource(
    section: ApiDocSection,
    examples: ApiExamples,
) {
    Section({ id(section.id) }) {
        H3({ classes("resource") }) { Text(section.title) }
        section.content(examples)
    }
}

/** Writes the section of a problem type: its name, then what the module writes for it. */
@Composable
private fun Problem(
    section: ApiDocSection,
    examples: ApiExamples,
) {
    Section({ id(section.id) }) {
        H3({ classes("resource", "mono") }) { Text(section.title) }
        section.content(examples)
    }
}
