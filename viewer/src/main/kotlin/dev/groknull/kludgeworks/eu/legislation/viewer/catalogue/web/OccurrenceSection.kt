// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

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

/** Writes the members, links and example of an occurrence. */
@Composable
internal fun OccurrenceSection(examples: ApiExamples) {
    P {
        Text(
            "An occurrence of a text, by its eId, with all its content and the footnotes that it refers to." +
                " Its JSON Schema is ",
        )
        MonoLink("/api/schemas/v1/occurrence.schema.json", "occurrence.schema.json")
        Text(". If the text has no such occurrence, the status is ")
        Mono("404 Not Found")
        Text(".")
    }
    ApiAspect("Members")
    ApiMembers {
        ApiMember("occurrence") {
            Text("The occurrence, as a block of the ")
            A("#text") { Text("text") }
            Text(".")
        }
        ApiMember("footnotes") {
            Text(
                "The footnotes that the occurrence refers to, in the order of the text." +
                    " Not in the answer if there are none.",
            )
        }
    }
    ApiAspect("Links")
    ApiMembers {
        ApiMember("up") { Text("The text.") }
        ApiMember("describedby") { Text("The JSON Schema of the answer.") }
    }
    ApiExampleCard(examples.of("act/occurrence"))
}
