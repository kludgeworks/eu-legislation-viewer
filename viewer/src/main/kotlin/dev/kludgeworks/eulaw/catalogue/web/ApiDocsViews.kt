// SPDX-License-Identifier: MIT
@file:JvmName("ApiDocsViews")

package dev.kludgeworks.eulaw.catalogue.web

import dev.kludgeworks.eulaw.catalogue.web.view.HandbookContents
import dev.kludgeworks.eulaw.site.ApiDocSection
import dev.kludgeworks.eulaw.site.ApiExamples
import dev.kludgeworks.eulaw.site.Frame
import dev.kludgeworks.eulaw.site.siteDocument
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
