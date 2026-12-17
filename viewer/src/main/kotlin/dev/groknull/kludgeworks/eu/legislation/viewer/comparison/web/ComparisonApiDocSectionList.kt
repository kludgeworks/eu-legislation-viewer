// SPDX-License-Identifier: MIT
@file:JvmName("ComparisonApiDocSectionList")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSections

/** Lists the comparison resources in the documentation of the API. */
public fun comparisonApiDocSections(): ApiDocSections =
    ApiDocSections(
        listOf(
            ApiDocSection.resource(order = 12, id = "comparison", title = "Comparison") { ComparisonSection(it) },
            ApiDocSection.resource(order = 13, id = "difference", title = "Difference") { DifferenceSection(it) },
        ),
    )
