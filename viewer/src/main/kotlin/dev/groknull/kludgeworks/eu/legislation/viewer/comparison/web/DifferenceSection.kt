// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembersScope
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Writes the resource "Difference" of the documentation of the API: its members, its links and its examples. */
@Composable
internal fun DifferenceSection(examples: ApiExamples) {
    P {
        Text("An occurrence of the text that changed between the two versions of a comparison. Its JSON Schema is ")
        A("/api/schemas/v1/difference.schema.json", { classes("mono") }) { Text("difference.schema.json") }
        Text(". The address of a deleted difference has ")
        Mono("deleted/")
        Text(
            " before the eId: the eId is that of the earlier text. If the comparison has no such difference, the" +
                " status is ",
        )
        Mono("404 Not Found")
        Text(".")
    }
    ApiAspect("Members")
    ApiMembers {
        DifferenceOccurrence()
        DifferenceOrigin()
        DifferenceWords()
    }
    ApiAspect("Links")
    ApiMembers {
        ApiMember("up") { Text("The comparison.") }
        ApiMember("describedby") { Text("The JSON Schema of the answer.") }
    }
    ApiExampleCard(examples.of("comparisons/difference"))
}

/** Writes the members that say which occurrence changed, and how much. */
@Composable
private fun ApiMembersScope.DifferenceOccurrence() {
    ApiMember("eId") {
        Text("The eId of the occurrence. For example, ")
        Mono("art_3")
        Text(" or ")
        Mono("anx/pnt_1.2")
        Text(".")
    }
    ApiMember("kind") {
        Mono("inserted")
        Text(": only the later version has the occurrence. ")
        Mono("deleted")
        Text(": only the earlier version has the occurrence. ")
        Mono("changed")
        Text(": the wording of the occurrence changed.")
    }
    ApiMember("occurrenceKind") {
        Text("What the occurrence is. For example, ")
        Mono("article")
        Text(".")
    }
    ApiMember("num") {
        Text("The number of the occurrence as printed. For example, ")
        Mono("(a)")
        Text(". Empty if it has none.")
    }
    ApiMember("inserted, deleted") { Text("How many words the change inserted and deleted.") }
    ApiMember("parent") {
        Text("The eId of the occurrence that holds the occurrence. Null for an outermost occurrence.")
    }
    ApiMember("section") {
        Text("The eId of the occurrence with a title that holds the occurrence, as the ")
        A("#outline") { Text("outline") }
        Text(
            " has them. A deleted occurrence with a title that the later text keeps as a kept deletion is not in" +
                " the outline: its section is the section of the later text where it was.",
        )
    }
    ApiMember("tags, earlierTags") {
        Text(
            "The tags of the later text and of the earlier text: which acts gave the occurrence its form, and" +
                " how.",
        )
    }
}

/** Writes the members that say which acts made the change, and from when it applies. */
@Composable
private fun ApiMembersScope.DifferenceOrigin() {
    ApiMember("amendments") {
        Text(
            "The changes that the Publications Office records at the occurrence between the two versions, as" +
                " in ",
        )
        A("#amendments") { Text("Amendments") }
        Text(".")
    }
    ApiMember("madeBy") { DifferenceMadeBy() }
    ApiMember("applies") { DifferenceApplies() }
    ApiMember("appeared") {
        Text("The text where the change first appears, where no act is named: ")
        Mono("text")
        Text(", the first day of its version, and ")
        Mono("consolidates")
        Text(", the acts that the version includes. Null where an act is named.")
    }
    ApiMember("notApplying") {
        Text("The change at the occurrence that does not yet apply on the later day of the law: its ")
        Mono("act")
        Text(" and the ")
        Mono("day")
        Text(". Null where each change applies.")
    }
    ApiMember("cells") { DifferenceCells() }
}

/** Writes the members that give the words of the change. */
@Composable
private fun ApiMembersScope.DifferenceWords() {
    ApiMember("before, after") { Text("The plain text of the occurrence before and after the change.") }
    ApiMember("runs") {
        Text("The runs of words, in order. ")
        Mono("op")
        Text(" is ")
        Mono("equal")
        Text(" for words in the two versions, ")
        Mono("insert")
        Text(" for words only in the later version, and ")
        Mono("delete")
        Text(" for words only in the earlier version. ")
        Mono("text")
        Text(
            " is the words. A line feed ends each paragraph, and each number and heading of an occurrence in" +
                " the occurrence, but not the last.",
        )
    }
    ApiMember("shown") {
        Text("The occurrence, as a block of the ")
        A("#text") { Text("text") }
        Text(". In its HTML, ")
        Mono("ins")
        Text(" and ")
        Mono("del")
        Text(" are around the words that changed. Its plain text is the text after the change.")
    }
}

/** Writes who made a difference: the acts, the candidates and the steps. */
@Composable
private fun DifferenceMadeBy() {
    Text("Who made the difference. ")
    Mono("acts")
    Text(" are the acts that made it, in the order that the texts include them. ")
    Mono("candidates")
    Text(" are the acts of which one made it, where the data does not say which. Each act has ")
    Mono("act")
    Text(", ")
    Mono("cited")
    Text(" and ")
    Mono("journal")
    Text(". ")
    Mono("steps")
    Text(" are the acts in their steps, oldest first: ")
    Mono("text")
    Text(" is the first day of the version that first includes the acts of the step, ")
    Mono("modification")
    Text(" is what they did, and ")
    Mono("forPart")
    Text(" are the acts of which a part applies in the step. Where no act made it, ")
    Mono("modification")
    Text(" says what happened to the occurrence.")
}

/** Writes from when the change of each act applies, and which source gave the day. */
@Composable
private fun DifferenceApplies() {
    Text("From when the change of each act applies. An act with no known date has no entry. For ")
    Mono("kind")
    Text(" ")
    Mono("applies")
    Text(", ")
    Mono("when")
    Text(" is ")
    Mono("from")
    Text(", ")
    Mono("fromMoreThanOneDay")
    Text(", ")
    Mono("setBy")
    Text(" or ")
    Mono("inForce")
    Text(", with ")
    Mono("day")
    Text(", ")
    Mono("entryIntoForce")
    Text(" and, for more than one day, ")
    Mono("starts")
    Text(". ")
    Mono("source")
    Text(" is which source gave the day: ")
    Mono("cellar")
    Text(", ")
    Mono("clause_and_journal")
    Text(", ")
    Mono("text")
    Text(" or ")
    Mono("not_confirmed")
    Text(". ")
    DifferenceAppliesClauses()
}

/** Writes the clauses that set the day of a change, and the corrigenda. */
@Composable
private fun DifferenceAppliesClauses() {
    Mono("clause")
    Text(" is the provisions of the act that set the date, ")
    Mono("amendedBy")
    Text(" the later acts that amended them, and ")
    Mono("setBy")
    Text(" the later acts that set the day. For ")
    Mono("kind")
    Text(" ")
    Mono("corrects")
    Text(", a corrigendum corrects the act ")
    Mono("corrected")
    Text(" from the day ")
    Mono("from")
    Text(", and ")
    Mono("firstIn")
    Text(" is the first day of the first text that has it.")
}

/** Writes the cells and rows of the tables of an occurrence that are different. */
@Composable
private fun DifferenceCells() {
    Text("The cells and the rows of the tables of the occurrence that are different, in order. For each one: ")
    Mono("rowId")
    Text(" and ")
    Mono("cellId")
    Text(", the same as ")
    Mono("cell")
    Text(" on the rows and the cells of the text; ")
    Mono("column")
    Text(", the words of the column head; ")
    Mono("change")
    Text(", ")
    Mono("cell")
    Text(", ")
    Mono("value")
    Text(" or ")
    Mono("wholeRow")
    Text("; and ")
    Mono("madeBy")
    Text(", ")
    Mono("applies")
    Text(", ")
    Mono("appeared")
    Text(" and ")
    Mono("notApplying")
    Text(", as for the occurrence.")
}
