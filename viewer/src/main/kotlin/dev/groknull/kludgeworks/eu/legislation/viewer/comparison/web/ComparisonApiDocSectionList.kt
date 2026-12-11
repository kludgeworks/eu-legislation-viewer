// SPDX-License-Identifier: MIT
@file:JvmName("ComparisonApiDocSectionList")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection

private const val COMPARISON_ORDER = 12
private const val DIFFERENCE_ORDER = 13

/**
 * The sections that the comparison gives to the documentation of the API: its resources, after
 * those of the catalogue. Each section has the kind, the order, the anchor and the title that its
 * jte template has in `ComparisonApiDocSections.java`.
 */
public val apiDocSections: List<ApiDocSection> =
    listOf(
        ApiDocSection.resource(COMPARISON_ORDER, "comparison", "Comparison") { ComparisonSection(it) },
        ApiDocSection.resource(DIFFERENCE_ORDER, "difference", "Difference") { DifferenceSection(it) },
    )
