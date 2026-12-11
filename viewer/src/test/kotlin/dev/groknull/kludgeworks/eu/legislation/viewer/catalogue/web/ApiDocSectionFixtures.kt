// SPDX-License-Identifier: MIT
@file:JvmName("ApiDocSectionFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

/** Writes the catalogue's section "root" of the documentation of the API, as the list gives it. */
public fun rootSection(
    words: Words,
    examples: ApiExamples,
): String = section(words, examples, "root")

/** Writes the catalogue's section [id] of the documentation of the API, as the list gives it. */
public fun section(
    words: Words,
    examples: ApiExamples,
    id: String,
): String {
    val section = apiDocSections.single { it.id == id }
    return render(words) { section.content(examples) }
}

/** Writes all the sections of the list, in its order. */
public fun sections(
    words: Words,
    examples: ApiExamples,
): String = render(words) { apiDocSections.forEach { it.content(examples) } }
