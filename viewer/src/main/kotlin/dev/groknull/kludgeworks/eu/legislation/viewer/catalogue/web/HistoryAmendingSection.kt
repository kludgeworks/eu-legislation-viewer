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
internal fun HistoryAmending(examples: ApiExamples) {
    ApiAspect("One amending act in the history on a day")
    P {
        Prose(
            """
            The state of one amending act on the day, and each of its changes to the text in the language with its
            state. It links to the history on the day, `up`. It gives each fact that the page of the amending act shows.
            An act that does not amend the act in the language answers 404.
            """,
        )
    }
    HistoryAmendingMembers()
    ApiExampleCard(examples.of("act/history-amending"))
}

@Composable
private fun HistoryAmendingMembers() {
    ApiMembers {
        ApiMember("day") { Prose("The day asked.") }
        ApiMember("act") {
            Prose("How the amending act is cited and where it was published, with the members of `act` above.")
        }
        ApiMember("amends") { Prose("The act that it amends, with the same members.") }
        ApiMember("state, applies, notApplying, notKnown, applying") {
            Prose("As the members of an amending act in the history on a day.")
        }
        ApiMember("inTheOrderOfTheText") {
            Prose(
                """
                `true` if the changes are in the order of the text. They are in the order of the data while no text of
                the act is prepared.
                """,
            )
        }
        ApiMember("wording") {
            Prose(
                """
                The two texts that show the wording of the changes: `from`, the date of the version before the first
                version with the amending act, and `to`, the date of that first version. The comparison of the two days
                shows each change. Null if no version has the amending act, or if one of the two texts is not prepared.
                """,
            )
        }
        ApiMember("changes") {
            P { Prose("Each change of the amending act to the text in the language. Each has:") }
            HistoryChangeMembers()
        }
        ApiMember("parts") {
            Prose(
                """
                The changes by the day from which they apply, in the order of the days. Each has `from`, the day,
                `changes`, how many changes apply from it, and `state`, the state on the day of a change that applies
                from it. The changes with no such day are last, with a null `from` and a null `state`.
                """,
            )
        }
        ApiMember("otherActs") {
            Prose("The CELEX numbers of the other acts that the first version with the amending act has.")
        }
        ApiMember("corrigenda") { Prose("The corrigenda of the amending act, as the corrigenda of the act above.") }
    }
}

@Composable
private fun HistoryChangeMembers() {
    ApiMembers {
        ApiMember("place") {
            Prose("Where, in words. For example, `Article 3, point 8`. Empty where the data has no name.")
        }
        ApiMember("location") { Prose("Where, as Cellar codes it.") }
        ApiMember("role") {
            Prose(
                """
                What the act did: `replacement`, `addition`, `deletion`, `repeal`, `amendment`, `extension`,
                `suspension`, `deferral` or `other`.
                """,
            )
        }
        ApiMember("from, until, languages") {
            Prose(
                """
                As the members of an amendment: the days as Cellar has them, and the only languages that it changes.
                """,
            )
        }
        ApiMember("appliesFrom") {
            Prose(
                """
                The day from which the change applies, as the dates of the amending act tell. Null if the data does not
                give one day.
                """,
            )
        }
        ApiMember("state") {
            Prose("The state of the change on the day, with the members of `state` above.")
        }
        ApiMember("occurrences") {
            Prose(
                """
                The eIds of the occurrences of the two texts that are the change. Empty if the two texts are not
                prepared.
                """,
            )
        }
    }
}
