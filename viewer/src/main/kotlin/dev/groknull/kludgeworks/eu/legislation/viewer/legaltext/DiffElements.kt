// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.TagElement

/** The writer for words, formulas and images deleted in a comparison. */
internal val diffElements: List<OwnElement> = listOf(OwnElement("diff/del") { DiffDeletion(it) })

@Composable
private fun DiffDeletion(element: Element) {
    TagElement<HTMLElement>("del", { classes("diff") }) {
        CompositionLocalProvider(
            LocalImageBinding provides LocalDeletedImageBinding.current,
            LocalDeletedSide provides true,
        ) {
            LegalChildren(element)
        }
    }
}
