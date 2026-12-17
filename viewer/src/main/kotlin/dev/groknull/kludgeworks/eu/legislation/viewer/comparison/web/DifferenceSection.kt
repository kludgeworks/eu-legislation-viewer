// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembersScope
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

/** Writes the resource "Difference" of the documentation of the API: its members, its links and its examples. */
@Composable
internal fun DifferenceSection(examples: ApiExamples) {
    P {
        Prose(
            """
            An occurrence of the text that changed between the two versions of a comparison. Its JSON Schema is
            [`difference.schema.json`](/api/schemas/v1/difference.schema.json). The address of a deleted difference
            has `deleted/` before the eId: the eId is that of the earlier text. If the comparison has no such
            difference, the status is `404 Not Found`.
            """,
        )
    }
    ApiAspect("Members")
    ApiMembers {
        DifferenceOccurrence()
        DifferenceOrigin()
        DifferenceWords()
    }
    ApiAspect("Links")
    ApiMembers {
        ApiMember("up") { Prose("The comparison.") }
        ApiMember("describedby") { Prose("The JSON Schema of the answer.") }
    }
    ApiExampleCard(examples.of("comparisons/difference"))
}

@Composable
private fun ApiMembersScope.DifferenceOccurrence() {
    ApiMember("eId") {
        Prose("The eId of the occurrence. For example, `art_3` or `anx/pnt_1.2`.")
    }
    ApiMember("kind") {
        Prose(
            """
            `inserted`: only the later version has the occurrence. `deleted`: only the earlier version has the
            occurrence. `changed`: the wording of the occurrence changed.
            """,
        )
    }
    ApiMember("occurrenceKind") {
        Prose("What the occurrence is. For example, `article`.")
    }
    ApiMember("num") {
        Prose("The number of the occurrence as printed. For example, `(a)`. Empty if it has none.")
    }
    ApiMember("inserted, deleted") { Prose("How many words the change inserted and deleted.") }
    ApiMember("parent") {
        Prose("The eId of the occurrence that holds the occurrence. Null for an outermost occurrence.")
    }
    ApiMember("section") {
        Prose(
            """
            The eId of the occurrence with a title that holds the occurrence, as the [outline](#outline) has them. A
            deleted occurrence with a title that the later text keeps as a kept deletion is not in the outline: its
            section is the section of the later text where it was.
            """,
        )
    }
    ApiMember("tags, earlierTags") {
        Prose("The tags of the later text and of the earlier text: which acts gave the occurrence its form, and how.")
    }
}

@Composable
private fun ApiMembersScope.DifferenceOrigin() {
    ApiMember("amendments") {
        Prose(
            """
            The changes that the Publications Office records at the occurrence between the two versions, as in
            [Amendments](#amendments).
            """,
        )
    }
    ApiMember("madeBy") { DifferenceMadeBy() }
    ApiMember("applies") { DifferenceApplies() }
    ApiMember("appeared") {
        Prose(
            """
            The text where the change first appears, where no act is named: `text`, the first day of its version,
            and `consolidates`, the acts that the version includes. Null where an act is named.
            """,
        )
    }
    ApiMember("notApplying") {
        Prose(
            """
            The change at the occurrence that does not yet apply on the later day of the law: its `act` and the
            `day`. Null where each change applies.
            """,
        )
    }
    ApiMember("cells") { DifferenceCells() }
}

@Composable
private fun ApiMembersScope.DifferenceWords() {
    ApiMember("before, after") { Prose("The plain text of the occurrence before and after the change.") }
    ApiMember("runs") {
        Prose(
            """
            The runs of words, in order. `op` is `equal` for words in the two versions, `insert` for words only in
            the later version, and `delete` for words only in the earlier version. `text` is the words. A line feed
            ends each paragraph, and each number and heading of an occurrence in the occurrence, but not the last.
            """,
        )
    }
    ApiMember("shown") {
        Prose(
            """
            The occurrence, as a block of the [text](#text). In its HTML, `ins` and `del` are around the words that
            changed. Its plain text is the text after the change.
            """,
        )
    }
}

@Composable
private fun DifferenceMadeBy() {
    Prose(
        """
        Who made the difference. `acts` are the acts that made it, in the order that the texts include them.
        `candidates` are the acts of which one made it, where the data does not say which. Each act has `act`,
        `cited` and `journal`. `steps` are the acts in their steps, oldest first: `text` is the first day of the
        version that first includes the acts of the step, `modification` is what they did, and `forPart` are the
        acts of which a part applies in the step. Where no act made it, `modification` says what happened to the
        occurrence.
        """,
    )
}

@Composable
private fun DifferenceApplies() {
    Prose(
        """
        From when the change of each act applies. An act with no known date has no entry. For `kind` `applies`,
        `when` is `from`, `fromMoreThanOneDay`, `setBy` or `inForce`, with `day`, `entryIntoForce` and, for more
        than one day, `starts`. `source` is which source gave the day: `cellar`, `clause_and_journal`, `text` or
        `not_confirmed`. `clause` is the provisions of the act that set the date, `amendedBy` the later acts that
        amended them, and `setBy` the later acts that set the day. For `kind` `corrects`, a corrigendum corrects the
        act `corrected` from the day `from`, and `firstIn` is the first day of the first text that has it.
        """,
    )
}

@Composable
private fun DifferenceCells() {
    Prose(
        """
        The cells and the rows of the tables of the occurrence that are different, in order. For each one: `rowId`
        and `cellId`, the same as `cell` on the rows and the cells of the text; `column`, the words of the column
        head; `change`, `cell`, `value` or `wholeRow`; and `madeBy`, `applies`, `appeared` and `notApplying`, as
        for the occurrence.
        """,
    )
}
