// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import org.jetbrains.compose.web.dom.DDescription
import org.jetbrains.compose.web.dom.DList
import org.jetbrains.compose.web.dom.DTerm
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Text

@Composable
internal fun About(about: AboutPage) {
    H1({ classes("title") }) { Say("about.heading") }
    Section({ id("what") }) {
        H2({ classes("part") }) { Say("about.what.heading") }
        P { Say("about.what.reader") }
        P { Say(about.authentic()) }
        P { Say(about.source()) }
    }
    Section({ id("privacy") }) {
        H2({ classes("part") }) { Say("about.privacy.heading") }
        P { Say("about.privacy.cookies") }
        DList({ classes("named") }) {
            DTerm({ classes("name") }) { Text("theme") }
            DDescription({ classes("meaning") }) { Say("about.privacy.theme") }
            DTerm({ classes("name") }) { Text("search") }
            DDescription({ classes("meaning") }) { Say("about.privacy.search") }
        }
        P { Say("about.privacy.shared") }
        P { Say("about.privacy.record") }
    }
    Section({ id("build") }) {
        H2({ classes("part") }) { Say("about.build.heading") }
        DList({ classes("named") }) {
            DTerm { Say("about.build.release") }
            DDescription({ classes("meaning", "mono") }) { Text(about.release()) }
        }
    }
}
