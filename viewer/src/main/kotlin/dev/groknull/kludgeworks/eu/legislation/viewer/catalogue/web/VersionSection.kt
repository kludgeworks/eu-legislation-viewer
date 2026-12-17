// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

@Composable
internal fun VersionSection() {
    P {
        Prose(
            """
            A version of an act: its original text, or a consolidated version. A version applies from its date until the
            date of the next version.
            """,
        )
    }
    ApiAspect("Members")
    VersionMembers()
    ApiAspect("Links")
    VersionLinks()
    VersionHistory()
}

@Composable
private fun VersionMembers() {
    ApiMembers {
        ApiMember("version") {
            Prose("Where it is in the versions: `oj` for the original text, or the day from which it applies.")
        }
        ApiMember("kind") { Prose("`original` or `consolidated`.") }
        ApiMember("date") { Prose("The day from which it applies.") }
        ApiMember("celex") { Prose("The CELEX number of the document that holds its text.") }
        ApiMember("interim") {
            Prose("`true` if the Publications Office can revise it at this time.")
        }
        ApiMember("integrates") {
            Prose("The CELEX numbers of the acts that the Publications Office consolidated in this version.")
        }
        ApiMember("languages") { Prose("The languages in which the viewer can show its text, by the EU's codes.") }
    }
}

@Composable
private fun VersionLinks() {
    ApiMembers {
        ApiMember("up") { Prose("The act.") }
        ApiMember("version-history") { Prose("The list of the versions of the act.") }
        ApiMember("predecessor-version") { Prose("The version before it. Not in the answer for the first version.") }
        ApiMember("successor-version") { Prose("The version after it. Not in the answer for the latest version.") }
        ApiMember("av:text") {
            Prose("Its [text](#text), one link for each language. The `hreflang` of the link gives the language.")
        }
    }
}

@Composable
private fun VersionHistory() {
    P {
        Prose(
            """
            The list of versions, `version-history`, has each version in `_embedded.item`, the first one first. It links
            to the act, `up`, to the first version, `first`, and to the latest version, `latest-version`.
            """,
        )
    }
}
