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
internal fun HistoryOnDay(examples: ApiExamples) {
    ApiAspect("The history on a day")
    P {
        Prose(
            """
            The same history, read for one day. It links to the history, `up`. It gives each fact that the History page
            of the act shows.
            """,
        )
    }
    HistoryDayMembers()
    HistoryDayLinks()
    ApiExampleCard(examples.of("act/history-on"))
    HistoryBetweenDays(examples)
}

/** Writes the members of the history on a day. */
@Composable
private fun HistoryDayMembers() {
    ApiMembers {
        ApiMember("day") { Prose("The day asked. With two days, the second day.") }
        ApiMember("first") { Prose("The first of two days. Null for one day.") }
        ApiMember("act") { HistoryDayAct() }
        ApiMember("state") { HistoryDayState() }
        ApiMember("repealedBy") {
            Prose("The acts that repealed the act, each cited as `act` is.")
        }
        ApiMember("dates") {
            Prose("The dates of the act itself, as in the [amendments](#amendments).")
        }
        ApiMember("unknownDays") {
            Prose("The provisions that set a day from which the act applies, where the data does not give the day.")
        }
        HistoryOnDayActs()
    }
}

/** Writes how the act is cited and where it was published. */
@Composable
private fun HistoryDayAct() {
    P { Prose("How the act is cited and where it was published. It has:") }
    ApiMembers {
        ApiMember("celex") { Prose("Its CELEX number.") }
        ApiMember("cited") {
            Prose("How it is cited. For example, `2022/1190`.")
        }
        ApiMember("title, titleLanguage") {
            Prose(
                """
                Its title and the code of the language of the title. The title is in the language of the history if the
                catalogue has it in that language. If not, it is in English. Null if the catalogue has no title.
                """,
            )
        }
        ApiMember("journal") {
            Prose(
                """
                Its place in the Official Journal: `series`, `number` or `issue`, the day `published`, and the
                `reference` as the Journal cites it. Null if the catalogue does not give it.
                """,
            )
        }
        ApiMember("eurLex") { Prose("Its address on EUR-Lex.") }
    }
}

/** Writes the state of the act on the day and the facts that give it. */
@Composable
private fun HistoryDayState() {
    P {
        Prose(
            """
            The state of the act itself on the day, with the facts that give it. A fact that does not belong to the
            state is null. It has:
            """,
        )
    }
    ApiMembers {
        ApiMember("state") {
            Prose(
                """
                `not_in_force`: the act is not yet in force. `not_applying`: the act is in force, and it does not apply
                yet. `in_part`: the act applies in part. `applies`: the act applies. `applies_provisionally`: the act
                applies provisionally, before it enters into force. It is not yet in force. `no_longer_in_force`: the
                act is no longer in force. `not_known`: the data does not tell the state.
                """,
            )
        }
        ApiMember("entryIntoForce") {
            Prose("The entry into force, for an act that is not yet in force.")
        }
        ApiMember("appliesFrom") {
            Prose("The day from which the act applies, if it applies from one day.")
        }
        ApiMember("appliesInFullFrom") {
            Prose("The day from which the whole act applies, for an act that applies in part.")
        }
        ApiMember("endOfValidity") {
            Prose("The end of validity, for an act that is no longer in force.")
        }
        ApiMember("repealedBy") { Prose("The CELEX numbers of the acts that repealed it.") }
        ApiMember("notKnownBecause") {
            Prose("Why the data does not tell the state. For example, `a_clause_sets_the_day`.")
        }
    }
}

/** Writes the links from the history on a day. */
@Composable
private fun HistoryDayLinks() {
    ApiAspect("Links")
    ApiMembers {
        ApiMember("av:amending") {
            Prose(
                """
                One amending act in the history on the day, with each of its changes. A template with one variable,
                `amending`: the CELEX number of the amending act. For example, `32019R0103`. The history of two days
                does not have this link.
                """,
            )
        }
        ApiMember("av:provision", id = "provision") {
            Prose(
                """
                The history of one provision of the text of the day. A template with one variable, `provision`: the path
                of the provision. For example, `art_6/par_2`. The history of two days does not have this link.
                """,
            )
        }
    }
}

@Composable
private fun HistoryBetweenDays(examples: ApiExamples) {
    ApiAspect("The history of two days")
    P {
        Prose(
            """
            The same members as the history on a day, for two days in their order. The `state` is null. The amending
            acts are in their state on the second day.
            """,
        )
    }
    ApiExampleCard(examples.of("act/history-between"))
}
