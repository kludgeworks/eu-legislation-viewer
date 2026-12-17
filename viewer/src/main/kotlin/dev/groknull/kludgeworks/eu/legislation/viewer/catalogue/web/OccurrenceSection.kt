// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

/** Writes the members, links and example of an occurrence. */
@Composable
internal fun OccurrenceSection(examples: ApiExamples) {
    P {
        Prose(
            """
            An occurrence of a text, by its eId, with all its content and the footnotes that it refers to. Its JSON
            Schema is [`occurrence.schema.json`](/api/schemas/v1/occurrence.schema.json). If the text has no such
            occurrence, the status is `404 Not Found`.
            """,
        )
    }
    ApiAspect("Members")
    ApiMembers {
        ApiMember("occurrence") {
            Prose("The occurrence, as a block of the [text](#text).")
        }
        ApiMember("footnotes") {
            Prose(
                """
                The footnotes that the occurrence refers to, in the order of the text. Not in the answer if there are
                none.
                """,
            )
        }
    }
    ApiAspect("Links")
    ApiMembers {
        ApiMember("up") { Prose("The text.") }
        ApiMember("describedby") { Prose("The JSON Schema of the answer.") }
    }
    ApiExampleCard(examples.of("act/occurrence"))
}
