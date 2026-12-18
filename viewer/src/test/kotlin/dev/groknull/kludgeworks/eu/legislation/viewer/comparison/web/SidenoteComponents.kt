// SPDX-License-Identifier: MIT
@file:JvmName("SidenoteComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenotePieces
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

public fun sidenote(
    words: Words,
    shown: DifferencesView.Shown,
    sidenote: SidenoteView?,
    pieces: SidenotePieces?,
    named: Boolean,
): String = render(words) { Sidenote(shown, sidenote, pieces, named) }
