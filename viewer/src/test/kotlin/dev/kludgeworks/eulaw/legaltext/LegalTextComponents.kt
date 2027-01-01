// SPDX-License-Identifier: MIT
@file:JvmName("LegalTextComponents")

package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.Element
import org.jetbrains.compose.web.composeHtmlToString
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** Writes [element] with [images]; each occurrence in [hooked] in a `div.hooked`, after [onHook]. */
public fun hookedHtml(
    element: Element,
    images: ImageBindings,
    hooked: Set<String>,
    onHook: Runnable,
): String {
    val hook: @Composable (Element) -> Unit = { occurrence ->
        onHook.run()
        Div({ classes("hooked") }) { LegalElementAsIs(occurrence) }
    }
    return composeHtmlToString(hydratable = false) {
        LegalTextScope(images, hooked.associateWith { hook }) { LegalElement(element) }
    }
}

/** Writes [element] with its changes: each sign is a `span.sign`; each eId of [history] has a `button.history`. */
public fun withChangesHtml(
    element: Element,
    images: ImageBindings,
    history: Set<String>,
): String {
    val historyTag: (Provision) -> (@Composable () -> Unit)? = { provision ->
        val eId = (provision as? Provision.Live)?.eId
        if (eId != null && eId in history) {
            { Button({ classes("history") }) { Text(eId) } }
        } else {
            null
        }
    }
    return composeHtmlToString(hydratable = false) {
        LegalTextWithChanges(element, images.current, images.deleted, historyTag) { number ->
            Span({ classes("sign") }) { Text(number.toString()) }
        }
    }
}

/** Writes [element] as one side of a change, with [images]. */
public fun excerptHtml(
    element: Element,
    images: ImageBinding?,
): String = composeHtmlToString(hydratable = false) { LegalExcerpt(element, images) }

/** Returns [address] as the legal text writes it. */
public fun address(address: String): String = legalAddress(address)
