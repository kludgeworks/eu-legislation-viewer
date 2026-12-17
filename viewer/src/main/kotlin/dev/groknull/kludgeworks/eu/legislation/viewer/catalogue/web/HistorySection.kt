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

/** Writes the history resource, its links and its examples. */
@Composable
internal fun HistorySection(examples: ApiExamples) {
    P {
        Prose(
            """
            The history of an act, by its changes to the text in one language: the state of the act itself for each day,
            and the state of each act that amends it. An amending act can change the text of some languages only, so the
            history is of one language. It links to the act, `up`.
            """,
        )
    }
    HistoryMembers()
    HistoryLinks()
    ApiExampleCard(examples.of("act/history"))
    HistoryOnDay(examples)
    HistoryAmending(examples)
    HistoryProvision(examples)
}

@Composable
private fun HistoryMembers() {
    ApiAspect("Members")
    ApiMembers {
        ApiMember("state") {
            P { Prose("The states of the act itself, as periods in order. Each has:") }
            ApiMembers {
                ApiMember("from") { Prose("The first day of the period. Null if it has no start.") }
                ApiMember("until") { Prose("The first day of the next period. Null if it has no end.") }
                ApiMember("value") { Prose("The state of the act in the period, as in the history on a day.") }
            }
        }
        ApiMember("amendingActs") {
            P { Prose("Each amending act, oldest first. Each has:") }
            ApiMembers {
                ApiMember("celex") { Prose("Its CELEX number.") }
                ApiMember("state") {
                    Prose(
                        """
                        Its state as a whole, as periods in order. The `value` of a period is the code of the state.
                        """,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryLinks() {
    ApiAspect("Links")
    ApiMembers {
        ApiMember("av:on") {
            Prose("The history on a day. A template with one variable, `day`. For example, `2022-02-14`.")
        }
        ApiMember("av:between") {
            Prose("The history of two days. A template with two variables, `from` and `to`.")
        }
    }
}
