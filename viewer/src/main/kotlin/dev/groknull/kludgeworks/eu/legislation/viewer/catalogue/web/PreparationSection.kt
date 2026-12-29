// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

/** Describes how the viewer prepares the texts of an act in one language. */
@Composable
internal fun PreparationSection() {
    P {
        Prose(
            """
            The preparation of the texts of an act in one language. The viewer converts the text of each version in that
            language, from the Formex of the Publications Office. See [Waiting](#waiting).
            """,
        )
    }
    ApiAspect("Members")
    PreparationMembers()
    P {
        Prose(
            """
            The state of each text is in `_embedded.item`. A text that is ready links to it, [`av:text`](#text). Each
            has:
            """,
        )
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
            Prose("The language, by the EU's code. For example, `eng`.")
        }
        ApiMember("started") {
            Prose(
                """
                When a request last put texts of the act in the queue: texts that the viewer did not have, or texts to
                try again. Null if no request put a text of it in the queue, because the viewer had them all.
                """,
            )
        }
        ApiMember("settledAt") {
            Prose(
                """
                When the last of those texts was made or failed. Null while the viewer prepares it, and when `started`
                is null.
                """,
            )
        }
        ApiMember("ready") { Prose("How many texts are ready.") }
        ApiMember("failed") { Prose("How many texts failed.") }
        ApiMember("converting") { Prose("How many texts the viewer makes now.") }
        ApiMember("ahead") {
            Prose(
                """
                About how many texts of all acts are before its texts in the queue, while the viewer makes none of its
                texts.
                """,
            )
        }
    }
}

/** Writes the members that describe the state of each text. */
@Composable
private fun PreparationItemMembers() {
    ApiMembers {
        ApiMember("version") {
            Prose("Where the version is in the versions: `oj`, or its date.")
        }
        ApiMember("celex") { Prose("The CELEX number of the document that holds the text.") }
        ApiMember("progress") {
            Prose("`waiting`, `converting`, `ready` or `failed`.")
        }
        ApiMember("attempt") {
            Prose(
                """
                The number of the try that runs, or of the last try that failed while the text waits. 0 before the first
                try and when the text is ready or failed.
                """,
            )
        }
        ApiMember("failure") {
            Prose("Why the text failed, as in the problem [`text-failed`](#text-failed). Null unless it failed.")
        }
        ApiMember("retryable") {
            Prose("`true` if to try again may help. Null unless it failed.")
        }
    }
}

/** Writes the links of the preparation. */
@Composable
private fun PreparationLinks() {
    ApiMembers {
        ApiMember("up") { Prose("The act.") }
        ApiMember("av:events", id = "events") { PreparationEvents() }
        ApiMember("av:retry", id = "retry") {
            Prose(
                """
                Tries again to make the texts that failed, if to try again may help. Send `POST`, with no body. The
                answer is `202 Accepted`, with the preparation. The link is there only while there is such a text.
                """,
            )
        }
    }
}

/** Describes the event stream and the events it sends. */
@Composable
private fun PreparationEvents() {
    P {
        Prose(
            """
            The changes of the preparation, as a stream of server-sent events (`text/event-stream`). Use it to wait for
            a text without asking again.
            """,
        )
    }
    ApiMembers {
        ApiMember("preparation") { Prose("The preparation changed. The data is its state, as JSON.") }
        ApiMember("settled") {
            Prose("Each text is ready or failed. The data is the state at the end. Then the stream ends.")
        }
    }
    P { Prose("The data has no links. To follow a link, ask for the preparation.") }
}
