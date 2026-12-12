// SPDX-License-Identifier: MIT
@file:JvmName("ActControls")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActText
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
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
import org.jetbrains.compose.web.dom.Option
import org.jetbrains.compose.web.dom.Select
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** The id of the field that chooses the act to compare with. */
private const val COMPARE_FIELD = "compare-with"

/**
 * Writes the number of changes that count. While the changes show, it is a link to the first
 * change, and a script makes it the step to the previous and the next change: "Change 1 of 73"
 * with the buttons Previous and Next, which are hidden until the script shows them. While the
 * changes are hidden, it is only the number. Writes nothing if no change counts.
 */
@Composable
internal fun Steps(
    address: ActAddress,
    page: ActPage,
    text: ActText?,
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
    first: ActText.Sign,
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
internal fun NextChange(next: ActText.Sign?) {
    if (next == null) return
    A(href = "#change-${next.number()}", attrs = { classes("next-change") }) { Say("act.change.next") }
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
