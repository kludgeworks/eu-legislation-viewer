// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import dev.groknull.kludgeworks.eu.legislation.viewer.site.MonoLink
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Writes the resource "Comparison" of the documentation of the API: its members, its links and its examples. */
@Composable
internal fun ComparisonSection(examples: ApiExamples) {
    P {
        Text(
            "The comparison of the text of an act in one language between two versions. It lists each provision" +
                " that changed. To get it, fill in the template ",
        )
        MonoLink("#comparisons", "av:comparisons")
        Text(" of the act with two days:")
    }
    ApiExampleCard(examples.of("comparisons/lookup"))
    P {
        Text(
            "The answer redirects to the comparison of the two texts that show the law on the two days. That is" +
                " the text of the version that applies on the day. If an amending act applies on the day and that" +
                " version does not include it, it is the text of the first version that includes the act. The" +
                " address keeps a day that is not the first day of its version, as ",
        )
        Mono("fromDay")
        Text(" or ")
        Mono("toDay")
        Text(".")
    }
    P {
        Text("If a text is not ready, the answer is ")
        Mono("202 Accepted")
        Text(". See ")
        A("#waiting") { Text("Waiting") }
        Text(".")
    }
    ApiAspect("Members")
    ComparisonMembers()
    ComparisonItems()
    ApiAspect("Links")
    ComparisonLinks()
    ApiExampleCard(examples.of("comparisons/comparison"))
}

/** Writes the members of a comparison. */
@Composable
private fun ComparisonMembers() {
    ApiMembers {
        ApiMember("from") { Text("The first day of the earlier version.") }
        ApiMember("to") { Text("The first day of the later version.") }
        ApiMember("fromDay, toDay") {
            Text(
                "The two days of the law that the comparison is of. Without a day in the address, it is the" +
                    " first day of the version.",
            )
        }
        ApiMember("language") {
            Text("The language, by the EU's code. For example, ")
            Mono("eng")
            Text(".")
        }
        ApiMember("amendingAct") {
            Text(
                "The act to which the comparison is limited. The differences are then those between the first" +
                    " text that includes the act and the text immediately before it. That text is after ",
            )
            Mono("from")
            Text(" and not after ")
            Mono("to")
            Text(". Null if it is not limited.")
        }
        ApiMember("withoutPreamble") {
            Mono("earlier")
            Text(" or ")
            Mono("later")
            Text(
                ": the text that has no preamble while the other has one. The comparison then does not compare" +
                    " the preambles. Null if the two have one or none has one.",
            )
        }
        ApiMember("amendingActs") { ComparisonAmendingActs() }
        ApiMember("madeBy") {
            Text(
                "The CELEX number of the one act that made each difference. Null if a difference has no known" +
                    " act, or if two or more acts made the differences.",
            )
        }
    }
}

/** Writes what the list of the amending acts of a comparison holds. */
@Composable
private fun ComparisonAmendingActs() {
    Text(
        "The amending acts between the two texts, in the order that the texts include them. Corrigenda are not" +
            " in the list, and acts that change only the text in other languages are not. Each has ",
    )
    Mono("act")
    Text(", its CELEX number, ")
    Mono("cited")
    Text(", for example ")
    Mono("2019/103")
    Text(", and ")
    Mono("journal")
    Text(", its reference in the Official Journal, or null.")
}

/** Writes what each difference in the list of a comparison holds. */
@Composable
private fun ComparisonItems() {
    P {
        Text("The differences are in ")
        Mono("_embedded.item")
        Text(", in the order of the text. Each has the members of a ")
        A("#difference") { Text("difference") }
        Text(" but not ")
        Mono("before")
        Text(", ")
        Mono("after")
        Text(", ")
        Mono("changes")
        Text(" and ")
        Mono("shown")
        Text(", and a link to the difference, ")
        Mono("self")
        Text(".")
    }
}

/** Writes the links of a comparison. */
@Composable
private fun ComparisonLinks() {
    ApiMembers {
        ApiMember("up") { Text("The act.") }
        ApiMember("av:difference") {
            Text("A ")
            A("#difference") { Text("difference") }
            Text(", by its path. A template with one variable, ")
            Mono("difference")
            Text(": the eId of the occurrence, for example ")
            Mono("anx/pnt_6.1.3")
            Text(". For a deleted occurrence, ")
            Mono("deleted/")
            Text(" comes before the eId, for example ")
            Mono("deleted/anx/pnt_6.1.3")
            Text(
                ". The later text can keep a deleted occurrence and have a live occurrence with the same eId:" +
                    " these are two differences.",
            )
        }
    }
}
