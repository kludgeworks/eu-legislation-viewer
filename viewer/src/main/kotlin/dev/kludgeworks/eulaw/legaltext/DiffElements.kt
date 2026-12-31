// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.kludgeworks.eulaw.content.AttributeNames.E_ID
import dev.kludgeworks.eulaw.content.Element
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.TagElement

/** The writer for words, formulas and images deleted in a comparison. */
internal val diffElements: List<OwnElement> = listOf(OwnElement("diff/del") { DiffDeletion(it) })

@Composable
private fun DiffDeletion(element: Element) {
    TagElement<HTMLElement>("del", { classes("diff") }) {
        CompositionLocalProvider(LocalImageBinding provides LocalDeletedImageBinding.current) {
            LegalChildren(element)
        }
    }
}

/** Writes earlier content with the earlier images and without eIds; copied footnotes without eIds. */
@Composable
internal fun EarlierContent(
    element: Element,
    content: @Composable () -> Unit,
) {
    val active = LocalChangeSign.current != null
    when {
        active && element.attribute("diff:earlier") != null -> {
            CompositionLocalProvider(
                LocalOmitSourceIds provides true,
                LocalImageBinding provides LocalDeletedImageBinding.current,
                content = content,
            )
        }

        active && element.attribute("diff:notes") != null -> {
            CompositionLocalProvider(LocalOmitSourceIds provides true, content = content)
        }

        else -> {
            content()
        }
    }
}

/** Adds `change` and `change-<kind>` to a numbered change, and `removed` to content only the earlier text has. */
internal fun AttrsScope<*>.changeAttributes(element: Element) {
    element.attribute("changeKind")?.let { classes("change", "change-$it") }
    if (element.attribute("diff:earlier") != null) classes("removed")
}

/** The eId of [element], or null in a copy. */
@Composable
internal fun occurrenceId(element: Element): String? {
    val copy = LocalOmitSourceIds.current
    return if (copy) null else element.attribute(E_ID)
}

/** Writes the anchor `change-<n>` with the sign of the numbered change. */
@Composable
internal fun ChangeSign(element: Element) {
    val number = element.attribute("change")?.toInt()
    val sign = LocalChangeSign.current
    if (number != null && sign != null) {
        Div({
            id("change-$number")
            classes("change-sign")
        }) {
            sign(number)
        }
    }
}
