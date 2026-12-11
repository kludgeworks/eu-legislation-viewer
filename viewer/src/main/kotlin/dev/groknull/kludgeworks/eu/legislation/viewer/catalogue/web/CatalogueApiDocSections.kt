// SPDX-License-Identifier: MIT
@file:JvmName("CatalogueApiDocSections")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection

/**
 * The sections that the catalogue gives to the documentation of the API: its resources and its
 * problem types. Each section has the kind, the order, the anchor and the title that its jte
 * template has in `ApiDocSections.java`.
 */
public val apiDocSections: List<ApiDocSection> =
    listOf(
        ApiDocSection.resource(1, "root", "Root") { RootSection(it) },
    )
