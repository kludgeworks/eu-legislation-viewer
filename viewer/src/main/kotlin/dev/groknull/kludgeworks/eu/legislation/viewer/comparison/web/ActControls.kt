// SPDX-License-Identifier: MIT
@file:JvmName("ActControls")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActText
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Details
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Summary
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaCurrent
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.attributes.FormMethod
import org.jetbrains.compose.web.attributes.action
import org.jetbrains.compose.web.attributes.method
import org.jetbrains.compose.web.attributes.name
import org.jetbrains.compose.web.attributes.selected
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Option
import org.jetbrains.compose.web.dom.Select
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul
import java.util.Locale

/** The id of the field that chooses the act to compare with. */
private const val COMPARE_FIELD = "compare-with"

/**
 * Writes the number of changes that count. While the changes show, it is a link to the first
 * change. A script adds the buttons Previous and Next and gives the number of the change that the
 * reader has reached. The buttons are hidden until the script shows them. While the
 * changes are hidden, it is only the number. Writes nothing if no change counts.
 */
@Composable
internal fun Steps(
    address: ActAddress,
    page: ActPage,
    text: ActText<ActPage.Change>?,
) {
    val count = page.count()
    val first = text?.first()?.orElse(null)
    when {
        count == 0 -> {}

        address.changesHidden() -> {
            Text(" ")
            Span({ classes("count") }) { Say(Message.of("act.changes").with("count", count)) }
        }

        first != null -> {
            StepsOf(count, first)
        }
    }
}

@Composable
private fun StepsOf(
    count: Int,
    first: ActText.Sign<ActPage.Change>,
) {
    val label = said("act.steps.label")
    Text(" ")
    Span({
        classes("steps")
        role("group")
        ariaLabel(label)
        attr("data-steps", "")
        attr("data-count", count.toString())
    }) {
        A(href = "#change-${first.number()}", attrs = { classes("count") }) {
            Say(Message.of("act.changes").with("count", count))
        }
        Span({
            classes("step")
            attr("data-step-at", "")
            attr("aria-live", "polite")
            attr("hidden", "")
        }) {}
        StepButton("act.step.previous", "data-step-previous")
        StepButton("act.step.next", "data-step-next")
    }
}

@Composable
private fun StepButton(
    key: String,
    marker: String,
) {
    Button({
        classes("step-button")
        attr("type", "button")
        attr(marker, "")
        attr("hidden", "")
    }) { Say(key) }
}

/**
 * Writes the link to the next change that counts, after the sign of a change that counts, for a
 * reader without the script. Writes nothing at the last change.
 */
@Composable
internal fun NextChange(next: ActText.Sign<ActPage.Change>?) {
    if (next == null) return
    val language = LocalViewerLanguage.current
    A(href = "#change-${next.number()}", attrs = {
        classes("next-change")
        viewerLanguage(language)
    }) { Say("act.change.next") }
}

/**
 * Writes the control that hides the changes, or shows them again, at the same address with or
 * without `changes=hidden`. Writes nothing if the page has no changes.
 */
@Composable
internal fun ChangesSwitch(
    address: ActAddress,
    page: ActPage,
) {
    if (page.changes().isEmpty()) return
    val hidden = address.changesHidden()
    Text(" ")
    A(href = address.withChanges(hidden).href(), attrs = { classes("switch") }) {
        Say(if (hidden) "act.changes.show" else "act.changes.hide")
    }
}

/** Writes the link that ends the comparison: the same address without the compared act. */
@Composable
internal fun EndComparison(address: ActAddress) {
    Text(" ")
    A(href = address.comparedWith(null).href(), attrs = { classes("end") }) { Say("act.compared.end") }
}

/**
 * Writes the form that compares the text with the text after a different amending act of the list.
 * It sends the act in the query parameter `with` of the same address, with the changes shown. A
 * reader without the script uses it too. Writes nothing if the list has no other act.
 */
@Composable
internal fun CompareWith(
    address: ActAddress,
    page: ActPage,
) {
    val choices = page.amendingActs().filter { !it.selected() }
    if (choices.isEmpty()) return
    val compared = page.comparedWith()?.reference()?.act()
    Form(attrs = {
        classes("compare")
        action(address.comparedWith(null).withChanges(true).path())
        method(FormMethod.Get)
    }) {
        Label(forId = COMPARE_FIELD, attrs = { classes("label") }) { Say("act.compare.label") }
        Select({
            id(COMPARE_FIELD)
            classes("choice")
            name("with")
        }) {
            for (line in choices) {
                val act = line.reference().act()
                Option(act.celex(), {
                    if (act == compared) selected()
                }) {
                    Say(
                        Message
                            .of(if (line.adopted()) "act.compare.adopted" else "act.compare.after")
                            .with("act", line.reference().cited()),
                    )
                }
            }
        }
        Button(attrs = {
            classes("compare-button")
            attr("type", "submit")
        }) { Say("act.compare.submit") }
    }
}

/**
 * Writes the language of the text and a link to the same address in each language of the act.
 */
@Composable
internal fun Languages(
    address: ActAddress,
    languages: Set<Language>,
) {
    if (languages.size < 2) return
    val current = address.language()
    val label = said(Message.of("act.languages.label").with("language", languageName(current)))
    Details({ classes("act-languages") }) {
        Summary({
            classes("language-summary")
            ariaLabel(label)
        }) {
            Span({ lang(current.iso()) }) { Say(languageName(current)) }
        }
        Ul({ classes("languages") }) {
            for (language in Language.inProtocolOrder().filter { it in languages }) {
                Li {
                    A(href = address.`in`(language).href(), attrs = {
                        classes("language")
                        attr("lang", language.iso())
                        attr("hreflang", language.iso())
                        if (language == current) ariaCurrent("page")
                    }) {
                        Say(languageName(language))
                    }
                }
            }
        }
    }
}

private fun languageName(language: Language): Message {
    val locale = Locale.forLanguageTag(language.iso())
    return Message.of("act.language").with("language", locale).`in`(locale)
}
