// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import org.jetbrains.compose.web.dom.DDescription
import org.jetbrains.compose.web.dom.DList
import org.jetbrains.compose.web.dom.DTerm
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Text

/**
 * Writes the About page: what the viewer is, what it keeps about a reader, and its release. The
 * home page links to each part by its anchor.
 */
@Composable
internal fun About(view: AboutView) {
    Handbook(view.contents()) {
        H1({ classes("title") }) { Say("about.heading") }
        WhatThisIs(view)
        Privacy(view.cookies())
        Software(view.release())
    }
}

@Composable
private fun WhatThisIs(view: AboutView) {
    AboutPart("what", "about.what.heading") {
        P { Say("about.what.reader") }
        P { Say(view.authentic()) }
        P { Say(view.source()) }
    }
}

@Composable
private fun Privacy(cookies: List<AboutView.Cookie>) {
    AboutPart("privacy", "about.privacy.heading") {
        P { Say("about.privacy.cookies") }
        DList({ classes("named") }) {
            for (cookie in cookies) {
                DTerm({ classes("name") }) { Text(cookie.name()) }
                DDescription({ classes("meaning") }) { Say(cookie.meaning()) }
            }
        }
        P { Say("about.privacy.shared") }
        P { Say("about.privacy.record") }
    }
}

@Composable
private fun Software(release: String) {
    AboutPart("build", "about.build.heading") {
        DList({ classes("named") }) {
            DTerm { Say("about.build.release") }
            DDescription({ classes("meaning", "mono") }) { Text(release) }
        }
    }
}

/** Writes a part of the page, with the anchor that the contents link to, and its heading. */
@Composable
private fun AboutPart(
    anchor: String,
    heading: String,
    content: @Composable () -> Unit,
) {
    Section({ id(anchor) }) {
        H2({ classes("part") }) { Say(heading) }
        content()
    }
}
