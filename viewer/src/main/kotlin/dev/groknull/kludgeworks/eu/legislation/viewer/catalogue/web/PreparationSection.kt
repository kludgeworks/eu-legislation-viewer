// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import dev.groknull.kludgeworks.eu.legislation.viewer.site.MonoLink
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Describes how the viewer prepares the texts of an act in one language. */
@Composable
internal fun PreparationSection() {
    P {
        Text(
            "The preparation of the texts of an act in one language. The viewer converts the text of each version" +
                " in that language, from the Formex of the Publications Office. See ",
        )
        A("#waiting") { Text("Waiting") }
        Text(".")
    }
    ApiAspect("Members")
    PreparationMembers()
    P {
        Text("The state of each text is in ")
        Mono("_embedded.item")
        Text(". A text that is ready links to it, ")
        MonoLink("#text", "av:text")
        Text(". Each has:")
    }
    PreparationItemMembers()
    ApiAspect("Links")
    PreparationLinks()
}

/** Writes the members that describe the preparation as a whole. */
@Composable
private fun PreparationMembers() {
    ApiMembers {
        ApiMember("language") {
            Text("The language, by the EU's code. For example, ")
            Mono("eng")
            Text(".")
        }
        ApiMember("started") { Text("When someone first asked for the act in the language.") }
        ApiMember("settledAt") {
            Text("When its last text was made or failed. Null while the viewer prepares it.")
        }
        ApiMember("ready") { Text("How many texts are ready.") }
        ApiMember("failed") { Text("How many texts failed.") }
        ApiMember("converting") { Text("How many texts the viewer makes now.") }
        ApiMember("ahead") {
            Text(
                "About how many texts of all acts are before its texts in the queue, while the viewer makes none" +
                    " of its texts.",
            )
        }
    }
}

/** Writes the members that describe the state of each text. */
@Composable
private fun PreparationItemMembers() {
    ApiMembers {
        ApiMember("version") {
            Text("Where the version is in the versions: ")
            Mono("oj")
            Text(", or its date.")
        }
        ApiMember("celex") { Text("The CELEX number of the document that holds the text.") }
        ApiMember("progress") {
            Mono("waiting")
            Text(", ")
            Mono("converting")
            Text(", ")
            Mono("ready")
            Text(" or ")
            Mono("failed")
            Text(".")
        }
        ApiMember("attempt") {
            Text(
                "The number of the try that runs, or of the last try that failed while the text waits." +
                    " 0 before the first try and when the text is ready or failed.",
            )
        }
        ApiMember("failure") {
            Text("Why the text failed, as in the problem ")
            MonoLink("#text-failed", "text-failed")
            Text(". Null unless it failed.")
        }
        ApiMember("retryable") {
            Mono("true")
            Text(" if to try again may help. Null unless it failed.")
        }
    }
}

/** Writes the links of the preparation. */
@Composable
private fun PreparationLinks() {
    ApiMembers {
        ApiMember("up") { Text("The act.") }
        ApiMember("av:events", id = "events") { PreparationEvents() }
        ApiMember("av:retry", id = "retry") {
            Text("Tries again to make the texts that failed, if to try again may help. Send ")
            Mono("POST")
            Text(", with no body. The answer is ")
            Mono("202 Accepted")
            Text(", with the preparation. The link is there only while there is such a text.")
        }
    }
}

/** Describes the event stream and the events it sends. */
@Composable
private fun PreparationEvents() {
    P {
        Text("The changes of the preparation, as a stream of server-sent events (")
        Mono("text/event-stream")
        Text("). Use it to wait for a text without asking again.")
    }
    ApiMembers {
        ApiMember("preparation") { Text("The preparation changed. The data is its state, as JSON.") }
        ApiMember("settled") {
            Text("Each text is ready or failed. The data is the state at the end. Then the stream ends.")
        }
    }
    P { Text("The data has no links. To follow a link, ask for the preparation.") }
}
