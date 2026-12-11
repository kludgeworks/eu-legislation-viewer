// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Describes the problem returned when the day asked is before the act first applies. */
@Composable
internal fun BeforeFirstVersionSection(examples: ApiExamples) {
    P {
        Text(
            "The day asked is before the first day on which the text of the act applies. " +
                "On that day, there is no law of the act. The status is ",
        )
        Mono("404 Not Found")
        Text(".")
    }
    ApiExampleCard(examples.of("act/before-first-version"))
    ApiMembers {
        ApiMember("day") { Text("The day asked.") }
        ApiMember("dateOfDocument") {
            Text(
                "The day on which the act was adopted or signed. It is there only if the Publications Office" +
                    " gives it.",
            )
        }
        ApiMember("firstApplies") { Text("The first day on which the text applies.") }
        ApiMember("firstVersion") { Text("The address of the first version.") }
    }
}
