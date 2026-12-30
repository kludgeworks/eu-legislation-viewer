// SPDX-License-Identifier: MIT
@file:JvmName("PreparingText")

package dev.kludgeworks.eulaw.comparison.web

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.catalogue.ActAddress
import dev.kludgeworks.eulaw.catalogue.Preparation
import dev.kludgeworks.eulaw.comparison.ActPage
import dev.kludgeworks.eulaw.site.Link
import dev.kludgeworks.eulaw.site.Message
import dev.kludgeworks.eulaw.site.Say
import dev.kludgeworks.eulaw.site.Swap
import dev.kludgeworks.eulaw.site.hxGet
import dev.kludgeworks.eulaw.site.hxSelect
import dev.kludgeworks.eulaw.site.hxSwap
import dev.kludgeworks.eulaw.site.hxTarget
import dev.kludgeworks.eulaw.site.hxTrigger
import dev.kludgeworks.eulaw.site.sseClose
import dev.kludgeworks.eulaw.site.sseConnect
import org.jetbrains.compose.web.attributes.FormMethod
import org.jetbrains.compose.web.attributes.action
import org.jetbrains.compose.web.attributes.method
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Ul

/** The event of the stream after which the page loads its content (ActController.SETTLED). */
private const val SETTLED = "settled"

/**
 * Writes the state of a page whose texts are being prepared: how many texts are ready of how many,
 * and a link that loads the page again.
 *
 * The words of the progress follow the stream of server-sent events at the address of the page: a
 * request that accepts only `text/event-stream` gets it. Each event replaces the words. The event
 * `settled` ends the stream, and the page then loads its own content in the place of this one. A
 * stream that ends before `settled` connects again and gets the progress at once. The link is for a
 * reader without the script.
 */
@Composable
internal fun PreparingState(
    address: ActAddress,
    preparation: Preparation,
) {
    Div({
        classes("preparing")
        hxGet(address.href())
        hxTrigger(SETTLED)
        hxSelect(".act-page")
        hxTarget("closest .act-page")
        hxSwap(Swap.OuterHtml)
    }) {
        P({
            classes("state")
            attr("aria-live", "polite")
            sseConnect(address.href())
            sseClose(SETTLED)
            attr("hx-headers", """{"Accept":"text/event-stream"}""")
        }) {
            Progress(preparation)
        }
        P({ classes("state") }) {
            A(href = address.href()) { Say("act.text.again") }
        }
    }
}

/** Writes the words of the progress of a preparation. */
@Composable
internal fun Progress(preparation: Preparation) {
    Say(
        Message
            .of("act.text.preparing")
            .with("ready", preparation.ready())
            .with("all", preparation.size()),
    )
}

/**
 * Writes the state of a page whose preparation failed: which text failed with its link to EUR-Lex,
 * the links to the texts on each side of it, and, if trying again may help, the form that tries
 * again (a `POST` to the address of the page).
 */
@Composable
internal fun FailedState(
    address: ActAddress,
    failed: ActPage.Failed?,
) {
    if (failed == null) {
        P({ classes("state") }) { Say("act.text.failed") }
        return
    }
    val version = failed.version()
    val onEurLex = Link.saying(version.eurLex(address.language()).toString(), Message.of("act.text.failed.eurlex"))
    P({ classes("state") }) {
        Say(
            Message
                .of("act.text.failed.version")
                .with("day", version.date())
                .with("link", onEurLex.toEurLex()),
        )
    }
    val sides = listOfNotNull(failed.before(), failed.after())
    if (sides.isNotEmpty()) {
        Ul({ classes("sides") }) {
            for (line in sides) {
                Li {
                    if (line.adopted()) {
                        A(href = address.adopted().href()) {
                            Say(Message.of("act.text.failed.adopted").with("act", line.reference().cited()))
                        }
                    } else {
                        A(href = address.after(line.reference().act()).href()) {
                            Say(Message.of("act.text.failed.after").with("act", line.reference().cited()))
                        }
                    }
                }
            }
        }
    }
    if (failed.preparation().retryable()) {
        Form(attrs = {
            classes("retry")
            action(address.href())
            method(FormMethod.Post)
        }) {
            Button(attrs = {
                classes("step-button")
                attr("type", "submit")
            }) { Say("act.text.retry") }
        }
    }
}
