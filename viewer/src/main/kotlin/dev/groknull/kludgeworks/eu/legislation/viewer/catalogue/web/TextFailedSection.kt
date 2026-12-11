// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiValue
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiValues
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Describes the problem returned when the viewer cannot make the text of a version. */
@Composable
internal fun TextFailedSection(examples: ApiExamples) {
    P {
        Text("The viewer could not make the text of the version in that language. The status is ")
        Mono("404 Not Found")
        Text(".")
    }
    ApiExampleCard(examples.of("act/text-failed"))
    ApiMembers {
        ApiMember("failure") {
            Text("Why the text failed:")
            ApiValues {
                ApiValue {
                    Mono("no-formex")
                    Text(": the Publications Office has no Formex of the text in that language.")
                }
                ApiValue {
                    Mono("out-of-scope")
                    Text(": the document is not a legal act.")
                }
                ApiValue {
                    Mono("misfiled")
                    Text(": the Formex is of a different document.")
                }
                ApiValue {
                    Mono("unsupported")
                    Text(": the Formex uses something that the viewer cannot convert at this time.")
                }
                ApiValue {
                    Mono("unavailable")
                    Text(": the Publications Office did not answer.")
                }
                ApiValue {
                    Mono("error")
                    Text(": a different error.")
                }
            }
        }
        ApiMember("retryable") {
            Mono("true")
            Text(" if trying again may help.")
        }
        ApiMember("preparation") { Text("The address of the preparation. Use it to try again.") }
    }
}
