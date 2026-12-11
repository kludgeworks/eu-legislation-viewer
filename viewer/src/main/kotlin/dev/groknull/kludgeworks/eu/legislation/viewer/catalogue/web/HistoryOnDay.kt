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

/** Writes the history on a day, its links and its example. */
@Composable
internal fun HistoryOnDay(examples: ApiExamples) {
    ApiAspect("The history on a day")
    P {
        Text("The same history, read for one day. It links to the history, ")
        Mono("up")
        Text(". It gives each fact that the History page of the act shows.")
    }
    HistoryDayMembers()
    HistoryDayLinks()
    ApiExampleCard(examples.of("act/history-on"))
}

/** Writes the members of the history on a day. */
@Composable
private fun HistoryDayMembers() {
    ApiMembers {
        ApiMember("day") { Text("The day asked. With two days, the second day.") }
        ApiMember("first") { Text("The first of two days. Null for one day.") }
        ApiMember("act") {
            HistoryDayAct()
        }
        ApiMember("state") {
            HistoryDayState()
        }
        ApiMember("repealedBy") {
            Text("The acts that repealed the act, each cited as ")
            Mono("act")
            Text(" is.")
        }
        ApiMember("dates") {
            Text("The dates of the act itself, as in the ")
            A("#amendments") { Text("amendments") }
            Text(".")
        }
        ApiMember("unknownDays") {
            Text(
                "The provisions that set a day from which the act applies, where the data does not" +
                    " give the day.",
            )
        }
        ApiMember("amendingActs") {
            HistoryDayAmendingActs()
        }
        ApiMember("between") {
            HistoryDayComparison()
        }
        ApiMember("corrigenda") {
            Text("The corrigenda of the act. Each has the members of ")
            Mono("act")
            Text(" above, and ")
            Mono("places")
            Text(": the provisions that it corrects, in words.")
        }
    }
}

/** Writes how the act is cited and where it was published. */
@Composable
private fun HistoryDayAct() {
    P { Text("How the act is cited and where it was published. It has:") }
    ApiMembers {
        ApiMember("celex") { Text("Its CELEX number.") }
        ApiMember("cited") {
            Text("How it is cited. For example, ")
            Mono("2022/1190")
            Text(".")
        }
        ApiMember("title, titleLanguage") {
            Text(
                "Its title and the code of the language of the title. The title is in the language of" +
                    " the history if the catalogue has it in that language. If not, it is in English." +
                    " Null if the catalogue has no title.",
            )
        }
        ApiMember("journal") {
            Text("Its place in the Official Journal: ")
            Mono("series")
            Text(", ")
            Mono("number")
            Text(" or ")
            Mono("issue")
            Text(", the day ")
            Mono("published")
            Text(", and the ")
            Mono("reference")
            Text(" as the Journal cites it. Null if the catalogue does not give it.")
        }
        ApiMember("eurLex") { Text("Its address on EUR-Lex.") }
    }
}

/** Writes the state of the act on the day and the facts that give it. */
@Composable
private fun HistoryDayState() {
    P {
        Text(
            "The state of the act itself on the day, with the facts that give it. A fact that does" +
                " not belong to the state is null. It has:",
        )
    }
    ApiMembers {
        ApiMember("state") {
            Mono("not_in_force")
            Text(": the act is not yet in force. ")
            Mono("not_applying")
            Text(": the act is in force, and it does not apply yet. ")
            Mono("in_part")
            Text(": the act applies in part. ")
            Mono("applies")
            Text(": the act applies. ")
            Mono("applies_provisionally")
            Text(": the act applies provisionally, before it enters into force. It is not yet in force. ")
            Mono("no_longer_in_force")
            Text(": the act is no longer in force. ")
            Mono("not_known")
            Text(": the data does not tell the state.")
        }
        ApiMember("entryIntoForce") {
            Text("The entry into force, for an act that is not yet in force.")
        }
        ApiMember("appliesFrom") {
            Text("The day from which the act applies, if it applies from one day.")
        }
        ApiMember("appliesInFullFrom") {
            Text("The day from which the whole act applies, for an act that applies in part.")
        }
        ApiMember("endOfValidity") {
            Text("The end of validity, for an act that is no longer in force.")
        }
        ApiMember("repealedBy") { Text("The CELEX numbers of the acts that repealed it.") }
        ApiMember("notKnownBecause") {
            Text("Why the data does not tell the state. For example, ")
            Mono("a_clause_sets_the_day")
            Text(".")
        }
    }
}

/** Writes the members of each amending act in the history on a day. */
@Composable
private fun HistoryDayAmendingActs() {
    P {
        Text("Each amending act, oldest first, in its state on the day. Each has the members of ")
        Mono("act")
        Text(" above, and:")
    }
    ApiMembers {
        ApiMember("state") {
            Text("Its state as a whole, as a code of the states above.")
        }
        ApiMember("applies") { Text("How many of its changes apply.") }
        ApiMember("notApplying") { Text("How many of its changes do not apply yet.") }
        ApiMember("notKnown") {
            Text("How many of its changes have a state that the data does not tell.")
        }
        ApiMember("changes") {
            Text("How many changes it makes to the text in the language.")
        }
        ApiMember("applying") {
            Text("When it applies, as its dates tell. Null if the data has no dates of it. Its ")
            Mono("kind")
            Text(" is ")
            Mono("from")
            Text(" (it applies from one ")
            Mono("day")
            Text("), ")
            Mono("from_more_than_one_day")
            Text(" (its parts apply from the ")
            Mono("days")
            Text("), ")
            Mono("set_by")
            Text(" (a provision sets the day, and the data does not give it) or ")
            Mono("in_force")
            Text(" (the data gives only the entry into force, as ")
            Mono("day")
            Text("). Its ")
            Mono("dates")
            Text(" are as the dates of the act.")
        }
    }
}

/** Writes what the history gives for the time between two days. */
@Composable
private fun HistoryDayComparison() {
    Text("For two days: ")
    Mono("textOnTheFirstDay")
    Text(", ")
    Mono("true")
    Text(
        " if the act has a text on the first day, and the CELEX numbers of the amending acts between" +
            " the days, ",
    )
    Mono("amendingActs")
    Text(". Null for one day.")
}

/** Writes the links from the history on a day. */
@Composable
private fun HistoryDayLinks() {
    ApiAspect("Links")
    ApiMembers {
        ApiMember("av:amending") {
            Text(
                "One amending act in the history on the day, with each of its changes. A template" +
                    " with one variable, ",
            )
            Mono("amending")
            Text(": the CELEX number of the amending act. For example, ")
            Mono("32019R0103")
            Text(". The history of two days does not have this link.")
        }
        ApiMember("av:provision", id = "provision") {
            Text("The history of one provision of the text of the day. A template with one variable, ")
            Mono("provision")
            Text(": the path of the provision. For example, ")
            Mono("art_6/par_2")
            Text(". The history of two days does not have this link.")
        }
    }
}
