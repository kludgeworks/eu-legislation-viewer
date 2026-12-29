// SPDX-License-Identifier: MIT
@file:JvmName("FindViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FindView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Link
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import org.jetbrains.compose.web.attributes.FormMethod
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.action
import org.jetbrains.compose.web.attributes.method
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Ol
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.springframework.experimental.compose.servlet.ComposeHtml

/** The id of the field, which its label names. */
private const val FIELD = "find-q"

/** The id of the line that says what the field takes, which the field names. */
private const val TAKES = "find-takes"

/** Returns the page Find. The bar has no field: the field of the page is the only one. */
public fun find(
    frame: Frame,
    view: FindView,
): ComposeHtml =
    siteDocument(frame, title = frame.words().text("find.title"), search = false) {
        Find(view)
    }

/**
 * Writes the page Find: the field with its label, its button and the line that says what it takes,
 * then the answer to what the reader typed.
 */
@Composable
private fun Find(view: FindView) {
    Div({ classes("find-page") }) {
        FindField(view.typed(), view.answer() is FindView.Nothing)
        when (val answer = view.answer()) {
            is FindView.Nothing -> {}

            is FindView.NotFound -> {
                P({ classes("answer") }) { Say("find.none") }
            }

            is FindView.NotAnswered -> {
                P({ classes("answer") }) { Say("find.unanswered") }
            }

            is FindView.Failed -> {
                P({ classes("answer") }) {
                    Say(if (answer.unavailable()) "find.failed" else "find.unreadable")
                }
            }

            is FindView.NotCovered -> {
                P({ classes("answer") }) {
                    Say(Message.of("find.notcovered").with("eurlex", eurLex(answer.eurLex().toString())))
                }
            }

            is FindView.NoSuchPage -> {
                P({ classes("answer") }) {
                    Say(
                        Message
                            .of("find.nosuchpage")
                            .with("first", Link.saying(answer.first(), Message.of("find.first"))),
                    )
                }
            }

            is FindView.NoPage -> {
                NoPage(answer.act())
            }

            is FindView.Matches -> {
                Matches(answer)
            }
        }
    }
}

/** Writes the field. Its label is the heading of the page. */
@Composable
private fun FindField(
    typed: String,
    first: Boolean,
) {
    Form(
        attrs = {
            classes("find")
            action("/")
            method(FormMethod.Get)
            role("search")
        },
    ) {
        H1({ classes("label") }) {
            Label(forId = FIELD) { Say("find.label") }
        }
        Div({ classes("row") }) {
            Input(InputType.Search) {
                id(FIELD)
                classes("field")
                attr("name", "q")
                attr("value", typed)
                attr("aria-describedby", TAKES)
                attr("required", "")
                if (first) attr("autofocus", "")
            }
            Button(attrs = {
                classes("go")
                attr("type", "submit")
            }) { Say("find.button") }
        }
        P({
            id(TAKES)
            classes("takes")
        }) { Say("find.takes") }
    }
}

/** Writes the one act that the viewer has no page for. */
@Composable
private fun NoPage(act: FindView.Entry) {
    Div({ classes("answer") }) {
        P({ classes("act") }) { Act(act) }
        P { Say(noPage(act)) }
    }
}

/** Writes the acts that match, each a link to its page, and the link to the next page. */
@Composable
private fun Matches(matches: FindView.Matches) {
    val label = said("find.matches")
    Ol({
        classes("matches")
        ariaLabel(label)
    }) {
        for (act in matches.acts()) {
            Li({ classes("match") }) {
                val page = act.page()
                if (page == null) {
                    Act(act)
                    P({ classes("no-page") }) { Say(noPage(act)) }
                } else {
                    A(href = page, attrs = { classes("act") }) { Act(act) }
                }
            }
        }
    }
    matches.next()?.let { next ->
        A(href = next, attrs = {
            classes("next")
            attr("rel", "next")
        }) { Say("find.next") }
    }
}

/** Writes the number of an act and its full title. */
@Composable
private fun Act(act: FindView.Entry) {
    act.number()?.let { number ->
        Span({ classes("number") }) { Text(number) }
        Text(" ")
    }
    Span({ classes("title") }) { Text(act.title()) }
}

/** The words that the viewer has no page for the act, with the link to the act on EUR-Lex. */
private fun noPage(act: FindView.Entry): Message {
    val link = eurLex(act.eurLex().toString())
    return Message.of("find.nopage").with("eurlex", link)
}

/** The link to [href] on EUR-Lex, which says "EUR-Lex". */
private fun eurLex(href: String): Link = Link.saying(href, Message.of("find.eurlex")).toEurLex()
