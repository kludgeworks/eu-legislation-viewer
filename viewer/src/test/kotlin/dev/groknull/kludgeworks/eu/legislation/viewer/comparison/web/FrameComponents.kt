// SPDX-License-Identifier: MIT
@file:JvmName("FrameComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ComparedView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render
import org.jetbrains.compose.web.dom.P

public fun comparedFrame(
    words: Words,
    view: ComparedView,
    code: String,
): String = render(words) { ComparedFrame(view, code) { P(attrs = { classes("content") }) } }
