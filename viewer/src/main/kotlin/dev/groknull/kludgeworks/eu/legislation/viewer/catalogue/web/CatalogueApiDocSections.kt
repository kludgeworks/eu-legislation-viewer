// SPDX-License-Identifier: MIT
@file:JvmName("CatalogueApiDocSections")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection

private const val ACT_ORDER = 3
private const val VERSION_ORDER = 4
private const val ON_ORDER = 5
private const val HISTORY_ORDER = 6
private const val AMENDMENTS_ORDER = 7
private const val TEXT_ORDER = 8
private const val OUTLINE_ORDER = 9
private const val OCCURRENCE_ORDER = 10
private const val PREPARATION_ORDER = 11

/**
 * The sections that the catalogue gives to the documentation of the API: its resources and its
 * problem types. Each section has the kind, the order, the anchor and the title that its jte
 * template has in `ApiDocSections.java`.
 */
public val apiDocSections: List<ApiDocSection> =
    listOf(
        ApiDocSection.resource(1, "root", "Root") { RootSection(it) },
        ApiDocSection.resource(2, "search", "Search") { SearchSection(it) },
        ApiDocSection.resource(ACT_ORDER, "act", "Act") { ActSection(it) },
        ApiDocSection.resource(VERSION_ORDER, "version", "Version") { VersionSection() },
        ApiDocSection.resource(ON_ORDER, "on", "The law on a day") { OnSection(it) },
        ApiDocSection.resource(HISTORY_ORDER, "history", "History") { HistorySection(it) },
        ApiDocSection.resource(AMENDMENTS_ORDER, "amendments", "Amendments") { AmendmentsSection() },
        ApiDocSection.resource(TEXT_ORDER, "text", "Text") { TextSection() },
        ApiDocSection.resource(OUTLINE_ORDER, "outline", "Outline") { OutlineSection() },
        ApiDocSection.resource(OCCURRENCE_ORDER, "occurrence", "Occurrence") { OccurrenceSection(it) },
        ApiDocSection.resource(PREPARATION_ORDER, "preparation", "Preparation") { PreparationSection() },
        ApiDocSection.problem(1, "before-first-version") { BeforeFirstVersionSection(it) },
        ApiDocSection.problem(2, "text-failed") { TextFailedSection(it) },
    )
