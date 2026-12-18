// SPDX-License-Identifier: MIT
@file:JvmName("OutlineComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

public fun comparisonOutline(
    words: Words,
    entries: List<OutlineView.Branch>,
): String = render(words) { ComparisonOutline(entries) }
