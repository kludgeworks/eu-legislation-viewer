// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiValues
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P

/** Describes the problem returned when the viewer cannot make the text of a version. */
@Composable
internal fun TextFailedSection(examples: ApiExamples) {
    P {
        Prose("The viewer could not make the text of the version in that language. The status is `404 Not Found`.")
    }
    ApiExampleCard(examples.of("act/text-failed"))
    ApiMembers {
        ApiMember("failure") {
            Prose("Why the text failed: ")
            ApiValues {
                Li {
                    Prose("`no-formex`: the Publications Office has no Formex of the text in that language.")
                }
                Li {
                    Prose("`out-of-scope`: the document is not a legal act.")
                }
                Li {
                    Prose("`misfiled`: the Formex is of a different document.")
                }
                Li {
                    Prose("`unsupported`: the Formex uses something that the viewer cannot convert at this time.")
                }
                Li {
                    Prose("`unavailable`: the Publications Office did not answer, or it did not give the file.")
                }
                Li {
                    Prose("`error`: a different error.")
                }
            }
        }
        ApiMember("retryable") {
            Prose("`true` if trying again may help.")
        }
        ApiMember("preparation") { Prose("The address of the preparation. Use it to try again.") }
    }
}
