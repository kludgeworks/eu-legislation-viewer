// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Writes the members and links of a version and describes the list of versions. */
@Composable
internal fun VersionSection() {
    P {
        Text(
            "A version of an act: its original text, or a consolidated version. A version applies from its date" +
                " until the date of the next version.",
        )
    }
    ApiAspect("Members")
    VersionMembers()
    ApiAspect("Links")
    VersionLinks()
    VersionHistory()
}

/** Writes the members of a version. */
@Composable
private fun VersionMembers() {
    ApiMembers {
        ApiMember("version") {
            Text("Where it is in the versions: ")
            Mono("oj")
            Text(" for the original text, or the day from which it applies.")
        }
        ApiMember("kind") {
            Mono("original")
            Text(" or ")
            Mono("consolidated")
            Text(".")
        }
        ApiMember("date") { Text("The day from which it applies.") }
        ApiMember("celex") { Text("The CELEX number of the document that holds its text.") }
        ApiMember("interim") {
            Mono("true")
            Text(" if the Publications Office can revise it at this time.")
        }
        ApiMember("integrates") {
            Text("The CELEX numbers of the acts that the Publications Office consolidated in this version.")
        }
        ApiMember("languages") {
            Text("The languages in which the viewer can show its text, by the EU's codes.")
        }
    }
}

/** Writes the links of a version. */
@Composable
private fun VersionLinks() {
    ApiMembers {
        ApiMember("up") { Text("The act.") }
        ApiMember("version-history") { Text("The list of the versions of the act.") }
        ApiMember("predecessor-version") { Text("The version before it. Not in the answer for the first version.") }
        ApiMember("successor-version") { Text("The version after it. Not in the answer for the latest version.") }
        ApiMember("av:text") {
            Text("Its ")
            A("#text") { Text("text") }
            Text(", one link for each language. The ")
            Mono("hreflang")
            Text(" of the link gives the language.")
        }
    }
}

/** Describes the list of versions of an act. */
@Composable
private fun VersionHistory() {
    P {
        Text("The list of versions, ")
        Mono("version-history")
        Text(", has each version in ")
        Mono("_embedded.item")
        Text(", the first one first. It links to the act, ")
        Mono("up")
        Text(", to the first version, ")
        Mono("first")
        Text(", and to the latest version, ")
        Mono("latest-version")
        Text(".")
    }
}
