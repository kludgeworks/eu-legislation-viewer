// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

@Composable
internal fun ActSection(examples: ApiExamples) {
    P { Prose("An EU act, by its CELEX number.") }
    ApiAspect("Members")
    ActMembers()
    ApiAspect("Links")
    ActLinksList()
    ApiExampleCard(examples.of("act/act"))
}

@Composable
private fun ActMembers() {
    ApiMembers {
        ApiMember("celex") { Prose("Its CELEX number.") }
        ApiMember("eli") {
            Prose("The path of its ELI. For example, `reg_impl/2015/1998`. Older acts have none.")
        }
        ApiMember("type") {
            Prose("Its resource type, as the code of the Publications Office. For example, `REG_IMPL`.")
        }
        ApiMember("titles") {
            Prose(
                """
                Its title in each language that the Publications Office has, by the EU's code of the language. For
                example, `eng`.
                """,
            )
        }
        ApiMember("dateOfDocument") { Prose("The day on which it was adopted or signed.") }
        ApiMember("inForce") {
            Prose("`true` if it is in force, as the Publications Office records it.")
        }
        ApiMember("endOfValidity") { Prose("The day on which it stops to apply. Null if it has no end.") }
    }
}

@Composable
private fun ActLinksList() {
    ApiMembers {
        ApiMember("version-history") {
            Prose("The list of its [versions](#version).")
        }
        ApiMember("latest-version") { Prose("Its latest version.") }
        ApiMember("av:on") {
            Prose("[The law on a day](#on). A template with one variable, `day`. For example, `2022-02-14`.")
        }
        ApiMember("av:history") {
            Prose(
                """
                Its [history](#history), by its changes to the text in one language. A template with one variable,
                `language`. For example, `eng`.
                """,
            )
        }
        ApiMember("av:amendments") {
            Prose("The [amendments](#amendments) of its provisions.")
        }
        ApiMember("av:comparisons", id = "comparisons") { ActComparisons() }
    }
}

@Composable
private fun ActComparisons() {
    P {
        Prose(
            """
            Finds the [comparison](#comparison) of its text in one language between the law on two days. The answer
            redirects to the comparison of the versions that apply on the two days. A template with these query
            parameters:
            """,
        )
    }
    ApiMembers {
        ApiMember("from") { Prose("The first day.") }
        ApiMember("to") {
            Prose("The second day. It must not be before `from`.")
        }
        ApiMember("language") {
            Prose("The language. For example, `eng`.")
        }
        ApiMember("amendingAct") {
            Prose(
                """
                Optional. The CELEX number of an act. The comparison then gives the changes between the first text that
                includes that act and the text immediately before it. That text must be after `from` and not after `to`.
                If it is not, the status is `404 Not Found`.
                """,
            )
        }
    }
    P {
        Prose("If `from`, `to` or `language` is missing, or `from` is after `to`, the status is `400 Bad Request`.")
    }
}
