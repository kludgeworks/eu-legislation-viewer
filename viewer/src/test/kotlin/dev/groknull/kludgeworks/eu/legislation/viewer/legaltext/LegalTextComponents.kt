// SPDX-License-Identifier: MIT
@file:JvmName("LegalTextComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import org.jetbrains.compose.web.composeHtmlToString
import org.jetbrains.compose.web.dom.Div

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
