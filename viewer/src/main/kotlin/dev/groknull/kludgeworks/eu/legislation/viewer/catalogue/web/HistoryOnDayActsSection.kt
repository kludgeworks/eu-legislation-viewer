// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembersScope
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

@Composable
internal fun ApiMembersScope.HistoryOnDayActs() {
    ApiMember("amendingActs") {
        P {
            Prose("Each amending act, oldest first, in its state on the day. Each has the members of `act` above, and:")
        }
        ApiMembers {
            ApiMember("state") { Prose("Its state as a whole, as a code of the states above.") }
            ApiMember("applies") { Prose("How many of its changes apply.") }
            ApiMember("notApplying") { Prose("How many of its changes do not apply yet.") }
            ApiMember("notKnown") { Prose("How many of its changes have a state that the data does not tell.") }
            ApiMember("changes") { Prose("How many changes it makes to the text in the language.") }
            ApiMember("applying") {
                Prose(
                    """
                    When it applies, as its dates tell. Null if the data has no dates of it. Its `kind` is `from` (it
                    applies from one `day`), `from_more_than_one_day` (its parts apply from the `days`), `set_by` (a
                    provision sets the day, and the data does not give it) or `in_force` (the data gives only the entry
                    into force, as `day`). Its `dates` are as the dates of the act.
                    """,
                )
            }
        }
    }
    ApiMember("between") {
        Prose(
            """
            For two days: `textOnTheFirstDay`, `true` if the act has a text on the first day, and the CELEX numbers of
            the amending acts between the days, `amendingActs`. Null for one day.
            """,
        )
    }
    ApiMember("corrigenda") {
        Prose(
            """
            The corrigenda of the act. Each has the members of `act` above, and `places`: the provisions that it
            corrects, in words.
            """,
        )
    }
}
