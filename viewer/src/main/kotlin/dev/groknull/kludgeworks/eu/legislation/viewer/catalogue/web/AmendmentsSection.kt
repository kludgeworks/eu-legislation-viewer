// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

/** Writes the changes to an act and the dates of the acts that made them. */
@Composable
internal fun AmendmentsSection() {
    P {
        Prose(
            """
            The changes that other acts made to the provisions of an act, as the Publications Office records them. It
            links to the act, `up`.
            """,
        )
    }
    ApiAspect("Members")
    ApiMembers {
        ApiMember("amendments") {
            P { Prose("Each change. It has:") }
            AmendmentMembers()
        }
        ApiMember("dates") {
            P { Prose("The dates of each amending act, by its CELEX number. Each date has:") }
            AmendmentDateMembers()
        }
    }
}

/** Writes the members of each change. */
@Composable
private fun AmendmentMembers() {
    ApiMembers {
        ApiMember("act") { Prose("The CELEX number of the amending act.") }
        ApiMember("cited") {
            Prose("How the Official Journal cites the amending act. For example, `2019/103`.")
        }
        ApiMember("location") {
            Prose("Where it acts, as the Publications Office codes it. For example, `AN PO 8.1.2.3 PTA (c)`.")
        }
        ApiMember("role") {
            Prose(
                """
                What it did: `replacement`, `addition`, `deletion`, `repeal`, `amendment`, `extension`, `suspension`,
                `deferral` or `other`.
                """,
            )
        }
        ApiMember("from") {
            Prose("The day from which it applies. Null if the Publications Office has none.")
        }
        ApiMember("until") {
            Prose("The day on which it ends, for a change that lapses. Null for the others.")
        }
        ApiMember("languages") {
            Prose("For an act that corrects only some languages: those languages. Empty if it changes all of them.")
        }
    }
}

/** Writes the members of each date. */
@Composable
private fun AmendmentDateMembers() {
    ApiMembers {
        ApiMember("date") {
            Prose("The day. Null if the Publications Office has a placeholder or a date that cannot be.")
        }
        ApiMember("kind") {
            Prose(
                """
                `entry_into_force`, `application`, `taking_effect` or `transposition`: the day from which the Member
                States apply a directive.
                """,
            )
        }
        ApiMember("forPart") {
            Prose("`true` if it is for a part of the act only.")
        }
        ApiMember("provisional") {
            Prose(
                """
                `true` if the act applies provisionally from it, before it enters into force. For example, an
                international agreement that applies from a day that a notice in the Official Journal gives.
                """,
            )
        }
        ApiMember("clause") {
            Prose("What sets it, as the Publications Office writes it. For example, `DATPUB +20 V ART 2`.")
        }
        ApiMember("source") { AmendmentDateSources() }
        ApiMember("provisions") { AmendmentDateProvisions() }
        ApiMember("from, days") {
            Prose(
                """
                What the clause counts the days from, for example `publication`, and how many days. Null if the clause
                counts no days.
                """,
            )
        }
        ApiMember("amendedBy, setBy") {
            Prose("The CELEX numbers of the acts that amended the date, and of the acts that set it.")
        }
    }
}

/** Lists the sources that can settle a date. */
@Composable
private fun AmendmentDateSources() {
    Prose("Which source settled the day: `cellar`, `clause_and_journal`, `text` or `not_confirmed`.")
}

/** Describes the provisions that set a date. */
@Composable
private fun AmendmentDateProvisions() {
    Prose(
        """
        The provisions that set it. Each has its `type` (`article` or `annex`), its `number`, and how the act cites
        it, `cited`.
        """,
    )
}
