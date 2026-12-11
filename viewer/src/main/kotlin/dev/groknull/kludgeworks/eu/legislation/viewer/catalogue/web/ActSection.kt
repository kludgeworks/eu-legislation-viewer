// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Writes the members, links and example of an EU act. */
@Composable
internal fun ActSection(examples: ApiExamples) {
    P { Text("An EU act, by its CELEX number.") }
    ApiAspect("Members")
    ActMembers()
    ApiAspect("Links")
    ActLinks()
    ApiExampleCard(examples.of("act/act"))
}

/** Writes the members of an act. */
@Composable
private fun ActMembers() {
    ApiMembers {
        ApiMember("celex") { Text("Its CELEX number.") }
        ApiMember("eli") {
            Text("The path of its ELI. For example, ")
            Mono("reg_impl/2015/1998")
            Text(". Older acts have none.")
        }
        ApiMember("type") {
            Text("Its resource type, as the code of the Publications Office. For example, ")
            Mono("REG_IMPL")
            Text(".")
        }
        ApiMember("titles") {
            Text(
                "Its title in each language that the Publications Office has, by the EU's code of the language." +
                    " For example, ",
            )
            Mono("eng")
            Text(".")
        }
        ApiMember("dateOfDocument") { Text("The day on which it was adopted or signed.") }
        ApiMember("inForce") {
            Mono("true")
            Text(" if it is in force, as the Publications Office records it.")
        }
        ApiMember("endOfValidity") {
            Text("The day on which it stops to apply. Null if it has no end.")
        }
    }
}

/** Writes the links of an act. */
@Composable
private fun ActLinks() {
    ApiMembers {
        ApiMember("version-history") {
            Text("The list of its ")
            A("#version") { Text("versions") }
            Text(".")
        }
        ApiMember("latest-version") { Text("Its latest version.") }
        ApiMember("av:on") {
            A("#on") { Text("The law on a day") }
            Text(". A template with one variable, ")
            Mono("day")
            Text(". For example, ")
            Mono("2022-02-14")
            Text(".")
        }
        ApiMember("av:history") {
            Text("Its ")
            A("#history") { Text("history") }
            Text(", by its changes to the text in one language. A template with one variable, ")
            Mono("language")
            Text(". For example, ")
            Mono("eng")
            Text(".")
        }
        ApiMember("av:amendments") {
            Text("The ")
            A("#amendments") { Text("amendments") }
            Text(" of its provisions.")
        }
        ApiMember("av:comparisons", id = "comparisons") { ActComparisons() }
    }
}

/** Writes what the comparison link does and which parameters it accepts. */
@Composable
private fun ActComparisons() {
    P {
        Text("Finds the ")
        A("#comparison") { Text("comparison") }
        Text(
            " of its text in one language between the law on two days. The answer redirects to the comparison" +
                " of the versions that apply on the two days. A template with these query parameters:",
        )
    }
    ApiMembers {
        ApiMember("from") { Text("The first day.") }
        ApiMember("to") {
            Text("The second day. It must not be before ")
            Mono("from")
            Text(".")
        }
        ApiMember("language") {
            Text("The language. For example, ")
            Mono("eng")
            Text(".")
        }
        ApiMember("amendingAct") {
            Text(
                "Optional. The CELEX number of an act. The comparison then gives the changes between the first text" +
                    " that includes that act and the text immediately before it. That text must be after ",
            )
            Mono("from")
            Text(" and not after ")
            Mono("to")
            Text(". If it is not, the status is ")
            Mono("404 Not Found")
            Text(".")
        }
    }
    P {
        Text("If ")
        Mono("from")
        Text(", ")
        Mono("to")
        Text(" or ")
        Mono("language")
        Text(" is missing, or ")
        Mono("from")
        Text(" is after ")
        Mono("to")
        Text(", the status is ")
        Mono("400 Bad Request")
        Text(".")
    }
}
