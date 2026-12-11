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
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

/** Writes the history resource, its links and its examples. */
@Composable
internal fun HistorySection(examples: ApiExamples) {
    P {
        Text(
            "The history of an act, by its changes to the text in one language: the state of the act" +
                " itself for each day, and the state of each act that amends it. An amending act can" +
                " change the text of some languages only, so the history is of one language. It links to" +
                " the act, ",
        )
        Mono("up")
        Text(".")
    }
    HistoryMembers()
    HistoryLinks()
    ApiExampleCard(examples.of("act/history"))
    HistoryOnDay(examples)
    HistoryBetweenDays(examples)
    HistoryAmendingAct(examples)
    HistoryProvision(examples)
}

/** Writes the members of the history of an act. */
@Composable
private fun HistoryMembers() {
    ApiAspect("Members")
    ApiMembers {
        ApiMember("state") {
            P { Text("The states of the act itself, as periods in order. Each has:") }
            ApiMembers {
                ApiMember("from") {
                    Text("The first day of the period. Null if it has no start.")
                }
                ApiMember("until") {
                    Text("The first day of the next period. Null if it has no end.")
                }
                ApiMember("value") {
                    Text("The state of the act in the period, as in the history on a day.")
                }
            }
        }
        ApiMember("amendingActs") {
            P { Text("Each amending act, oldest first. Each has:") }
            ApiMembers {
                ApiMember("celex") { Text("Its CELEX number.") }
                ApiMember("state") {
                    Text("Its state as a whole, as periods in order. The ")
                    Mono("value")
                    Text(" of a period is the code of the state.")
                }
            }
        }
    }
}

/** Writes the links to the history on a day and the history of two days. */
@Composable
private fun HistoryLinks() {
    ApiAspect("Links")
    ApiMembers {
        ApiMember("av:on") {
            Text("The history on a day. A template with one variable, ")
            Mono("day")
            Text(". For example, ")
            Mono("2022-02-14")
            Text(".")
        }
        ApiMember("av:between") {
            Text("The history of two days. A template with two variables, ")
            Mono("from")
            Text(" and ")
            Mono("to")
            Text(".")
        }
    }
}

/** Writes the history of two days and its example. */
@Composable
private fun HistoryBetweenDays(examples: ApiExamples) {
    ApiAspect("The history of two days")
    P {
        Text("The same members as the history on a day, for two days in their order. The ")
        Mono("state")
        Text(" is null. The amending acts are in their state on the second day.")
    }
    ApiExampleCard(examples.of("act/history-between"))
}
