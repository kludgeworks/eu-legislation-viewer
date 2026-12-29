// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActText
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalTextWithChanges
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Alternatives
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Link
import dev.groknull.kludgeworks.eu.legislation.viewer.site.LocalWords
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaCurrent
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Article
import org.jetbrains.compose.web.dom.Aside
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Header
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.Ol
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

private const val TEXT = "act-text"
private const val OUTLINE = "act-outline"
private const val ACTS = "act-acts"

/** Writes the links to the reading sections before the site bar. */
@Composable
internal fun ActSkipLinks(hasOutline: Boolean) {
    A(href = "#$TEXT", attrs = { classes("skip-link") }) { Say("act.skip.text") }
    if (hasOutline) {
        A(href = "#$OUTLINE", attrs = { classes("skip-link") }) { Say("act.skip.outline") }
    }
    A(href = "#$ACTS", attrs = { classes("skip-link") }) { Say("act.skip.acts") }
}

/**
 * Writes the place The act, in the order of importance of the design: the title, which text this is
 * with the number of changes, then the legal text with the changes in their position, the outline,
 * the list of amending acts and the official text on EUR-Lex. The legal text is first in the
 * document, so a narrow window shows it before the outline and the list.
 */
@Composable
internal fun TheAct(
    address: ActAddress,
    page: ActPage,
    text: ReadyText?,
    detail: ActDetail? = null,
    textLanguage: String? = null,
) {
    val textLabel = said("act.text.label")
    Div({ classes("act-page") }) {
        Header({ classes("act-head") }) {
            page.title()?.let { title ->
                H1({
                    classes("title")
                    textLanguage?.let { lang(it) }
                }) { Text(title) }
            }
        }
        WhichText(address, page, text?.text)
        Div({ classes("act-columns") }) {
            Article({
                classes(TEXT)
                id(TEXT)
                attr("tabindex", "-1")
                ariaLabel(textLabel)
            }) {
                TextOrState(address, page, text, detail, textLanguage)
            }
            Div({ classes("act-rails") }) {
                Rails(address, page, textLanguage)
            }
        }
    }
}

/**
 * Writes the outline and the list of amending acts with the official text on EUR-Lex. A window too
 * narrow for three columns shows them in one rail beside the text.
 */
@Composable
private fun Rails(
    address: ActAddress,
    page: ActPage,
    textLanguage: String?,
) {
    val outlineLabel = said("act.outline.label")
    val actsLabel = said("act.acts.label")
    if (page.outline().isNotEmpty()) {
        Nav({
            classes(OUTLINE)
            id(OUTLINE)
            attr("tabindex", "-1")
            ariaLabel(outlineLabel)
        }) {
            H2({ classes("label") }) { Say("act.outline.label") }
            Sections(page.outline(), marked = !address.changesHidden())
        }
    }
    Aside({
        classes(ACTS)
        id(ACTS)
        attr("tabindex", "-1")
        ariaLabel(actsLabel)
    }) {
        AmendingActs(address, page, textLanguage)
        P({ classes("official") }) {
            Say(
                Message
                    .of("act.official")
                    .with("link", Link.saying(page.eurLex().toString(), Message.of("act.official.link")).toEurLex()),
            )
        }
    }
}

/**
 * Writes the line that says which text this is, the act it is compared with, the number of changes
 * with the step to the previous and the next, and the control that hides or shows the changes. It
 * is a child of the page, not of its head, so that it stays in view while the text scrolls.
 */
@Composable
private fun WhichText(
    address: ActAddress,
    page: ActPage,
    text: ActText<ActPage.Change>?,
) {
    val selected = page.selected()
    val label = said("act.which.label")
    P({
        classes("which")
        role("region")
        ariaLabel(label)
    }) {
        Span({ classes("selected") }) {
            Say(textOf(selected))
            Applies(selected)
        }
        page.comparedWith()?.let { other ->
            Text(" ")
            Span({ classes("compared") }) {
                Say(
                    if (other.adopted()) {
                        Message.of("act.compared.adopted").with("act", other.reference().cited())
                    } else {
                        Message.of("act.compared.after").with("act", other.reference().cited())
                    },
                )
            }
            EndComparison(address)
        }
        Steps(address, page, text)
        if (text != null) ChangesSwitch(address, page)
    }
}

/** Returns the words for which text the line gives: after an amending act, or the act as adopted. */
private fun textOf(line: ActPage.ActLine): Message =
    Message
        .of(if (line.adopted()) "act.which.adopted" else "act.which.after")
        .with("act", line.reference().cited())

/**
 * Writes from when the act of [line] applies: its day, or where the act gives an event, the clause
 * that sets it. Writes nothing if the data has neither.
 */
@Composable
private fun Applies(line: ActPage.ActLine) {
    val day = line.appliesFrom()
    val clauses =
        line
            .applicationClauses()
            .flatMap { it.clause().provisions() }
            .map { it.cited() }
            .distinct()
    when {
        day != null -> {
            Text(" ")
            Say(Message.of("act.applies.from").with("day", day))
        }

        clauses.isNotEmpty() -> {
            Text(" ")
            Say(Message.of("act.applies.clause").with("clauses", clauses))
        }
    }
}

@Composable
private fun TextOrState(
    address: ActAddress,
    page: ActPage,
    ready: ReadyText?,
    detail: ActDetail?,
    textLanguage: String?,
) {
    when (val texts = page.texts()) {
        is ActPage.Ready -> {
            if (ready == null) {
                FailedState(address, null)
            } else {
                val text = ready.text
                val withHistory = page.withAHistory().toSet()
                val counted = text.signs().filter { it.counts() }
                val nextOf = counted.zipWithNext().associate { (sign, next) -> sign.number() to next }
                val viewerLanguage = textLanguage?.let { LocalWords.current.language() }
                Div({ textLanguage?.let { lang(it) } }) {
                    CompositionLocalProvider(LocalViewerLanguage provides viewerLanguage) {
                        LegalTextWithChanges(
                            text.element(),
                            ready.images,
                            ready.deletedImages,
                            historyTag = { path ->
                                val provision = ProvisionId.ofPath(path)
                                if (provision in withHistory) {
                                    { HistoryTag(ActDetailAddress(address, null, provision, null), detail) }
                                } else {
                                    null
                                }
                            },
                        ) { number ->
                            text.sign(number).orElse(null)?.let {
                                val change = ActDetailAddress(address, it.change().id(), null, null)
                                ActSign(it, change)
                                if (it.counts()) NextChange(nextOf[it.number()])
                                DetailSlot(change, detail)
                            }
                        }
                    }
                }
            }
        }

        is ActPage.Preparing -> {
            PreparingState(address, texts.preparation())
        }

        is ActPage.Failed -> {
            FailedState(address, texts.preparation())
        }

        is ActPage.NoText -> {
            P({ classes("state") }) {
                Say(
                    Message
                        .of(if (page.selected().adopted()) "act.text.none.adopted" else "act.text.none.after")
                        .with("act", page.selected().reference().cited()),
                )
            }
        }
    }
}

/**
 * Writes the sign at a change: the act or acts that made it, and the day from which it applies
 * where that is not the day of its act. A change that a different act made is not counted, and
 * its sign says so by its class.
 */
@Composable
private fun ActSign(
    sign: ActText.Sign<ActPage.Change>,
    address: ActDetailAddress,
) {
    val language = LocalViewerLanguage.current
    val acts = sign.change().acts().map { it.cited() }
    val possible = sign.change().possibleActs().map { it.cited() }
    val label =
        if (acts.isNotEmpty() || possible.isNotEmpty()) {
            said(Message.of("act.change.open").with("acts", acts.ifEmpty { possible }))
        } else {
            said("act.change.open.unknown")
        }
    A(address.href(), {
        id(address.opener)
        ariaLabel(label)
        opens(address)
        classes("act-sign")
        viewerLanguage(language)
        if (!sign.counts()) classes("other")
        sign.step()?.let { attr("data-step", it.toString()) }
    }) {
        when {
            acts.isNotEmpty() -> {
                Span({ classes("acts") }) { Say(Message.of("act.sign.made").with("acts", acts)) }
            }

            possible.isNotEmpty() -> {
                Span({ classes("acts") }) {
                    Say(Message.of("act.sign.possible").with("acts", Alternatives(possible)))
                }
            }

            else -> {
                Say("act.change.open.unknown")
            }
        }
        for (day in sign.change().differentDays()) {
            Span({ classes("day") }) { Say(Message.of("act.sign.day").with("day", day)) }
        }
    }
}

/**
 * Writes the outline: each part links to its provision in the text. A changed part has its mark
 * only if [marked], while the changes show.
 */
@Composable
private fun Sections(
    sections: List<ActPage.Section>,
    marked: Boolean,
) {
    Ul({ classes("sections") }) {
        for (section in sections) {
            Li {
                A(href = "#${section.eId()}", attrs = { classes("section") }) {
                    Text(listOf(section.number(), section.heading()).filter { it.isNotBlank() }.joinToString(" "))
                }
                if (marked && (section.changed() || section.holdsChanges())) {
                    Text(" ")
                    Span({ classes("changed") }) { Say("act.outline.changed") }
                }
                if (section.children().isNotEmpty()) {
                    Sections(section.children(), marked)
                }
            }
        }
    }
}

/**
 * Writes the list of amending acts in the order of the read model, the act as adopted first, each
 * a link to the text after it; then the corrigenda as one statement. An act that no act changed has
 * a statement in the place of the list.
 */
@Composable
private fun AmendingActs(
    address: ActAddress,
    page: ActPage,
    textLanguage: String?,
) {
    H2({ classes("label") }) { Say("act.acts.label") }
    if (page.unamended()) {
        P({ classes("unamended") }) { Say("act.acts.none") }
    } else {
        Ol({ classes("lines") }) {
            for (line in page.amendingActs()) {
                Li {
                    val href =
                        if (line.adopted()) {
                            address.adopted().href()
                        } else {
                            address.after(line.reference().act()).href()
                        }
                    A(href = href, attrs = {
                        classes("line")
                        if (line.selected()) ariaCurrent("page")
                    }) {
                        Span({ classes("number") }) { Text(line.reference().cited()) }
                        Span({ classes("day") }) { Applies(line) }
                        line.title()?.let { title ->
                            Span({
                                classes("title")
                                textLanguage?.let { lang(it) }
                            }) { Text(title) }
                        }
                    }
                }
            }
        }
        CompareWith(address, page)
    }
    if (page.corrigenda().isNotEmpty()) {
        P({ classes("corrigenda") }) {
            Say(
                Message
                    .of("act.corrigenda")
                    .with(
                        "corrigenda",
                        page.corrigenda().map { Link.naming(it.eurLex().toString(), it.cited()).toEurLex() },
                    ),
            )
        }
    }
}
