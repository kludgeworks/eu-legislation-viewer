// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Writes the changes to an act and the dates of the acts that made them. */
@Composable
internal fun AmendmentsSection() {
    P {
        Text(
            "The changes that other acts made to the provisions of an act, as the Publications Office records them." +
                " It links to the act, ",
        )
        Mono("up")
        Text(".")
    }
    ApiAspect("Members")
    ApiMembers {
        ApiMember("amendments") {
            P { Text("Each change. It has:") }
            AmendmentMembers()
        }
        ApiMember("dates") {
            P { Text("The dates of each amending act, by its CELEX number. Each date has:") }
            AmendmentDateMembers()
        }
    }
}

/** Writes the members of each change. */
@Composable
private fun AmendmentMembers() {
    ApiMembers {
        ApiMember("act") { Text("The CELEX number of the amending act.") }
        ApiMember("cited") {
            Text("How the Official Journal cites the amending act. For example, ")
            Mono("2019/103")
            Text(".")
        }
        ApiMember("location") {
            Text("Where it acts, as the Publications Office codes it. For example, ")
            Mono("AN PO 8.1.2.3 PTA (c)")
            Text(".")
        }
        ApiMember("role") {
            Text("What it did: ")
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
        ApiMember("from") {
            Text("The day from which it applies. Null if the Publications Office has none.")
        }
        ApiMember("until") {
            Text("The day on which it ends, for a change that lapses. Null for the others.")
        }
        ApiMember("languages") {
            Text("For an act that corrects only some languages: those languages. Empty if it changes all of them.")
        }
    }
}

/** Writes the members of each date. */
@Composable
private fun AmendmentDateMembers() {
    ApiMembers {
        ApiMember("date") {
            Text("The day. Null if the Publications Office has a placeholder or a date that cannot be.")
        }
        ApiMember("kind") {
            Mono("entry_into_force")
            Text(", ")
            Mono("application")
            Text(", ")
            Mono("taking_effect")
            Text(" or ")
            Mono("transposition")
            Text(": the day from which the Member States apply a directive.")
        }
        ApiMember("forPart") {
            Mono("true")
            Text(" if it is for a part of the act only.")
        }
        ApiMember("provisional") {
            Mono("true")
            Text(
                " if the act applies provisionally from it, before it enters into force." +
                    " For example, an international agreement that applies from a day that a notice in the" +
                    " Official Journal gives.",
            )
        }
        ApiMember("clause") {
            Text("What sets it, as the Publications Office writes it. For example, ")
            Mono("DATPUB +20 V ART 2")
            Text(".")
        }
        ApiMember("source") { AmendmentDateSources() }
        ApiMember("provisions") { AmendmentDateProvisions() }
        ApiMember("from, days") {
            Text("What the clause counts the days from, for example ")
            Mono("publication")
            Text(", and how many days. Null if the clause counts no days.")
        }
        ApiMember("amendedBy, setBy") {
            Text("The CELEX numbers of the acts that amended the date, and of the acts that set it.")
        }
    }
}

/** Lists the sources that can settle a date. */
@Composable
private fun AmendmentDateSources() {
    Text("Which source settled the day: ")
    Mono("cellar")
    Text(", ")
    Mono("clause_and_journal")
    Text(", ")
    Mono("text")
    Text(" or ")
    Mono("not_confirmed")
    Text(".")
}

/** Describes the provisions that set a date. */
@Composable
private fun AmendmentDateProvisions() {
    Text("The provisions that set it. Each has its ")
    Mono("type")
    Text(" (")
    Mono("article")
    Text(" or ")
    Mono("annex")
    Text("), its ")
    Mono("number")
    Text(", and how the act cites it, ")
    Mono("cited")
    Text(".")
}
