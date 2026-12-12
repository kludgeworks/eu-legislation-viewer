// SPDX-License-Identifier: MIT
@file:JvmName("LegalTextViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import org.jetbrains.compose.web.composeHtmlToString

/** The key of the renderer's storage, which each render of a legal text reuses. */
internal const val KEY = "legal-text"

/** Returns [element] and everything in it as HTML, with no marker of hydration. */
public fun html(element: Element): String = html(listOf(element), images = null)

/** Renders [elements] in order with the images of their text. */
public fun html(
    elements: List<Element>,
    images: ImageBinding?,
): String = composeHtmlToString(hydratable = false, key = KEY, content = legalTextContent(elements, images))

/** Provides the content shared by stored-text rendering and validation tests. */
internal fun legalTextContent(
    elements: List<Element>,
    images: ImageBinding?,
): @Composable () -> Unit =
    {
        CompositionLocalProvider(LocalImageBinding provides images) {
            elements.forEach { LegalText(it) }
        }
    }
