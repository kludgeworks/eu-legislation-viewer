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

/** Writes the history of one amending act on a day and its example. */
@Composable
internal fun HistoryAmendingAct(examples: ApiExamples) {
    ApiAspect("One amending act in the history on a day")
    P {
        Text(
            "The state of one amending act on the day, and each of its changes to the text in the" +
                " language with its state. It links to the history on the day, ",
        )
        Mono("up")
        Text(
            ". It gives each fact that the page of the amending act shows. An act that does not amend" +
                " the act in the language answers 404.",
        )
    }
    HistoryAmendingMembers()
    ApiExampleCard(examples.of("act/history-amending"))
}

/** Writes the members of one amending act in the history on a day. */
@Composable
private fun HistoryAmendingMembers() {
    ApiMembers {
        ApiMember("day") { Text("The day asked.") }
        ApiMember("act") {
            Text("How the amending act is cited and where it was published, with the members of ")
            Mono("act")
            Text(" above.")
        }
        ApiMember("amends") { Text("The act that it amends, with the same members.") }
        ApiMember("state, applies, notApplying, notKnown, applying") {
            Text("As the members of an amending act in the history on a day.")
        }
        ApiMember("inTheOrderOfTheText") {
            Mono("true")
            Text(
                " if the changes are in the order of the text. They are in the order of the data" +
                    " while no text of the act is prepared.",
            )
        }
        ApiMember("wording") {
            Text("The two texts that show the wording of the changes: ")
            Mono("from")
            Text(", the date of the version before the first version with the amending act, and ")
            Mono("to")
            Text(
                ", the date of that first version. The comparison of the two days shows each change." +
                    " Null if no version has the amending act, or if one of the two texts is not prepared.",
            )
        }
        ApiMember("changes") {
            HistoryAmendingChanges()
        }
        ApiMember("parts") {
            HistoryAmendingParts()
        }
        ApiMember("otherActs") {
            Text("The CELEX numbers of the other acts that the first version with the amending act has.")
        }
        ApiMember("corrigenda") {
            Text("The corrigenda of the amending act, as the corrigenda of the act above.")
        }
    }
}

/** Writes the members of each change to the text. */
@Composable
private fun HistoryAmendingChanges() {
    P { Text("Each change of the amending act to the text in the language. Each has:") }
    ApiMembers {
        ApiMember("place") {
            Text("Where, in words. For example, ")
            Mono("Article 3, point 8")
            Text(". Empty where the data has no name.")
        }
        ApiMember("location") { Text("Where, as Cellar codes it.") }
        ApiMember("role") {
            HistoryChangeRole()
        }
        ApiMember("from, until, languages") {
            Text(
                "As the members of an amendment: the days as Cellar has them, and the only languages" +
                    " that it changes.",
            )
        }
        ApiMember("appliesFrom") {
            Text(
                "The day from which the change applies, as the dates of the amending act tell. Null" +
                    " if the data does not give one day.",
            )
        }
        ApiMember("state") {
            Text("The state of the change on the day, with the members of ")
            Mono("state")
            Text(" above.")
        }
        ApiMember("occurrences") {
            Text(
                "The eIds of the occurrences of the two texts that are the change. Empty if the two" +
                    " texts are not prepared.",
            )
        }
    }
}

/** Writes the codes for what an amending act did to the text. */
@Composable
private fun HistoryChangeRole() {
    Text("What the act did: ")
    Mono("replacement")
    Text(", ")
    Mono("addition")
    Text(", ")
    Mono("deletion")
    Text(", ")
    Mono("repeal")
    Text(", ")
    Mono("amendment")
    Text(", ")
    Mono("extension")
    Text(", ")
    Mono("suspension")
    Text(", ")
    Mono("deferral")
    Text(" or ")
    Mono("other")
    Text(".")
}

/** Writes how the changes are grouped by the day from which they apply. */
@Composable
private fun HistoryAmendingParts() {
    Text("The changes by the day from which they apply, in the order of the days. Each has ")
    Mono("from")
    Text(", the day, ")
    Mono("changes")
    Text(", how many changes apply from it, and ")
    Mono("state")
    Text(
        ", the state on the day of a change that applies from it. The changes with no such day are" +
            " last, with a null ",
    )
    Mono("from")
    Text(" and a null ")
    Mono("state")
    Text(".")
}
