// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import dev.groknull.kludgeworks.eu.legislation.viewer.site.MonoLink
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Describes the outline of a text and lists the members of each entry. */
@Composable
internal fun OutlineSection() {
    P {
        Text(
            "The outline of a text: the occurrences that have a title, in order. These are the articles, the annexes," +
                " the divisions, and the levels of an annex that have a heading. It does not list an occurrence that" +
                " an act deleted and that the text keeps as a kept deletion. It does not list a level in a cell of a" +
                " table. It links to the text, ",
        )
        Mono("up")
        Text(", and to an occurrence by its eId, ")
        MonoLink("#occurrence", "av:occurrence")
        Text(".")
    }
    ApiAspect("Members")
    ApiMembers {
        ApiMember("entries") {
            P { Text("The outermost occurrences. Each has:") }
            ApiMembers {
                ApiMember("eId") {
                    Text("Its eId. For example, ")
                    Mono("art_3")
                    Text(".")
                }
                ApiMember("kind") {
                    Text("What it is. For example, ")
                    Mono("article")
                    Text(".")
                }
                ApiMember("num") {
                    Text("Its number as printed. For example, ")
                    Mono("Article 3")
                    Text(". Empty if it has none.")
                }
                ApiMember("heading") { Text("Its heading. Empty if it has none.") }
                ApiMember("entries") { Text("The occurrences below it.") }
            }
        }
    }
}
