// SPDX-License-Identifier: MIT
@file:JvmName("ApiDocSectionFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

/** Writes the comparison's section [id] of the documentation of the API, as the list gives it. */
public fun section(
    words: Words,
    examples: ApiExamples,
    id: String,
): String {
    val section = apiDocSections.single { it.id == id }
    return render(words) { section.content(examples) }
}
