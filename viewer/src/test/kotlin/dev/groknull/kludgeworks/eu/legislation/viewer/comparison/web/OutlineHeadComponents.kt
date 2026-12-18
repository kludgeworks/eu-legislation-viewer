// SPDX-License-Identifier: MIT
@file:JvmName("OutlineHeadComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

public fun outlineHead(
    words: Words,
    total: Int,
): String = render(words) { OutlineHead(total) }

public fun outlineRail(
    words: Words,
    outline: OutlineView,
    total: Int,
): String = render(words) { OutlineRail(outline, total) }
