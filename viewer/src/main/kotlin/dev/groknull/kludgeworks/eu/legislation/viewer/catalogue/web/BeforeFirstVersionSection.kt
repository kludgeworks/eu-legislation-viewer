// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

/** Describes the problem returned when the day asked is before the act first applies. */
@Composable
internal fun BeforeFirstVersionSection(examples: ApiExamples) {
    P {
        Prose(
            """
            The day asked is before the first day on which the text of the act applies. On that day, there is no law of
            the act. The status is `404 Not Found`.
            """,
        )
    }
    ApiExampleCard(examples.of("act/before-first-version"))
    ApiMembers {
        ApiMember("day") { Prose("The day asked.") }
        ApiMember("dateOfDocument") {
            Prose(
                """
                The day on which the act was adopted or signed. It is there only if the Publications Office gives it.
                """,
            )
        }
        ApiMember("firstApplies") { Prose("The first day on which the text applies.") }
        ApiMember("firstVersion") { Prose("The address of the first version.") }
    }
}
