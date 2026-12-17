// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

/** Writes the resource "Comparison" of the documentation of the API: its members, its links and its examples. */
@Composable
internal fun ComparisonSection(examples: ApiExamples) {
    P {
        Prose(
            """
            The comparison of the text of an act in one language between two versions. It lists each provision that
            changed. To get it, fill in the template [`av:comparisons`](#comparisons) of the act with two days:
            """,
        )
    }
    ApiExampleCard(examples.of("comparisons/lookup"))
    P {
        Prose(
            """
            The answer redirects to the comparison of the two texts that show the law on the two days. That is the
            text of the version that applies on the day. If an amending act applies on the day and that version does
            not include it, it is the text of the first version that includes the act. The address keeps a day that
            is not the first day of its version, as `fromDay` or `toDay`.
            """,
        )
    }
    P {
        Prose("If a text is not ready, the answer is `202 Accepted`. See [Waiting](#waiting).")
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
        ApiMember("from") { Prose("The first day of the earlier version.") }
        ApiMember("to") { Prose("The first day of the later version.") }
        ApiMember("fromDay, toDay") {
            Prose(
                """
                The two days of the law that the comparison is of. Without a day in the address, it is the first day
                of the version.
                """,
            )
        }
        ApiMember("language") {
            Prose("The language, by the EU's code. For example, `eng`.")
        }
        ApiMember("amendingAct") {
            Prose(
                """
                The act to which the comparison is limited. The differences are then those between the first text
                that includes the act and the text immediately before it. That text is after `from` and not after
                `to`. Null if it is not limited.
                """,
            )
        }
        ApiMember("withoutPreamble") {
            Prose(
                """
                `earlier` or `later`: the text that has no preamble while the other has one. The comparison then
                does not compare the preambles. Null if the two have one or none has one.
                """,
            )
        }
        ApiMember("amendingActs") { ComparisonAmendingActs() }
        ApiMember("madeBy") {
            Prose(
                """
                The CELEX number of the one act that made each difference. Null if a difference has no known act, or
                if two or more acts made the differences.
                """,
            )
        }
    }
}

/** Writes what the list of the amending acts of a comparison holds. */
@Composable
private fun ComparisonAmendingActs() {
    Prose(
        """
        The amending acts between the two texts, in the order that the texts include them. Corrigenda are not in the
        list, and acts that change only the text in other languages are not. Each has `act`, its CELEX number,
        `cited`, for example `2019/103`, and `journal`, its reference in the Official Journal, or null.
        """,
    )
}

/** Writes what each difference in the list of a comparison holds. */
@Composable
private fun ComparisonItems() {
    P {
        Prose(
            """
            The differences are in `_embedded.item`, in the order of the text. Each has the members of a
            [difference](#difference) but not `before`, `after`, `changes` and `shown`, and a link to the
            difference, `self`.
            """,
        )
    }
}

/** Writes the links of a comparison. */
@Composable
private fun ComparisonLinks() {
    ApiMembers {
        ApiMember("up") { Prose("The act.") }
        ApiMember("av:difference") {
            Prose(
                """
                A [difference](#difference), by its path. A template with one variable, `difference`: the eId of the
                occurrence, for example `anx/pnt_6.1.3`. For a deleted occurrence, `deleted/` comes before the eId,
                for example `deleted/anx/pnt_6.1.3`. The later text can keep a deleted occurrence and have a live
                occurrence with the same eId: these are two differences.
                """,
            )
        }
    }
}
