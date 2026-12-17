// SPDX-License-Identifier: MIT
@file:JvmName("CatalogueApiDocSectionList")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSections

/** Lists the catalogue resources and problem types in the documentation of the API. */
public fun catalogueApiDocSections(): ApiDocSections =
    ApiDocSections(
        listOf(
            ApiDocSection.resource(order = 1, id = "root", title = "Root") { RootSection(it) },
            ApiDocSection.resource(order = 2, id = "search", title = "Search") { SearchSection(it) },
            ApiDocSection.resource(order = 3, id = "act", title = "Act") { ActSection(it) },
            ApiDocSection.resource(order = 4, id = "version", title = "Version") { _ -> VersionSection() },
            ApiDocSection.resource(order = 5, id = "on", title = "The law on a day") { OnSection(it) },
            ApiDocSection.resource(order = 6, id = "history", title = "History") { HistorySection(it) },
            ApiDocSection.resource(order = 7, id = "amendments", title = "Amendments") { _ -> AmendmentsSection() },
            ApiDocSection.resource(order = 8, id = "text", title = "Text") { _ -> TextSection() },
            ApiDocSection.resource(order = 9, id = "outline", title = "Outline") { _ -> OutlineSection() },
            ApiDocSection.resource(order = 10, id = "occurrence", title = "Occurrence") { OccurrenceSection(it) },
            ApiDocSection.resource(order = 11, id = "preparation", title = "Preparation") { _ -> PreparationSection() },
            ApiDocSection.problem(order = 1, name = "before-first-version") { BeforeFirstVersionSection(it) },
            ApiDocSection.problem(order = 2, name = "text-failed") { TextFailedSection(it) },
        ),
    )
