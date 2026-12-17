// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

/** Describes the outline of a text and lists the members of each entry. */
@Composable
internal fun OutlineSection() {
    P {
        Prose(
            """
            The outline of a text: the occurrences that have a title, in order. These are the articles, the annexes, the
            divisions, and the levels of an annex that have a heading. It does not list an occurrence that an act
            deleted and that the text keeps as a kept deletion. It does not list a level in a cell of a table. It links
            to the text, `up`, and to an occurrence by its eId, [`av:occurrence`](#occurrence).
            """,
        )
    }
    ApiAspect("Members")
    ApiMembers {
        ApiMember("entries") {
            P { Prose("The outermost occurrences. Each has:") }
            ApiMembers {
                ApiMember("eId") {
                    Prose("Its eId. For example, `art_3`.")
                }
                ApiMember("kind") {
                    Prose("What it is. For example, `article`.")
                }
                ApiMember("num") {
                    Prose("Its number as printed. For example, `Article 3`. Empty if it has none.")
                }
                ApiMember("heading") { Prose("Its heading. Empty if it has none.") }
                ApiMember("entries") { Prose("The occurrences below it.") }
            }
        }
    }
}
