// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembersScope
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

@Composable
internal fun ApiMembersScope.HistoryOnDayActs() {
    ApiMember("amendingActs") {
        P {
            Text("Each amending act, oldest first, in its state on the day. Each has the members of ")
            Mono("act")
            Text(" above, and:")
        }
        ApiMembers {
            ApiMember("state") { Text("Its state as a whole, as a code of the states above.") }
            ApiMember("applies") { Text("How many of its changes apply.") }
            ApiMember("notApplying") { Text("How many of its changes do not apply yet.") }
            ApiMember("notKnown") { Text("How many of its changes have a state that the data does not tell.") }
            ApiMember("changes") { Text("How many changes it makes to the text in the language.") }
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
    ApiMember("between") {
        Text("For two days: ")
        Mono("textOnTheFirstDay")
        Text(", ")
        Mono("true")
        Text(
            " if the act has a text on the first day, and the CELEX numbers of the amending acts" +
                " between the days, ",
        )
        Mono("amendingActs")
        Text(". Null for one day.")
    }
    ApiMember("corrigenda") {
        Text("The corrigenda of the act. Each has the members of ")
        Mono("act")
        Text(" above, and ")
        Mono("places")
        Text(": the provisions that it corrects, in words.")
    }
}
