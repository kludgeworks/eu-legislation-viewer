// SPDX-License-Identifier: MIT
@file:JvmName("ApiDocsViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import org.springframework.experimental.compose.servlet.ComposeHtml

public fun apiDocs(
    frame: Frame,
    contents: HandbookContents,
    resources: List<ApiDocSection>,
    problems: List<ApiDocSection>,
    examples: ApiExamples,
): ComposeHtml =
    siteDocument(frame, title = frame.words().text("api.title")) {
        Handbook(contents) { ApiDocsPage(frame, resources, problems, examples) }
    }
