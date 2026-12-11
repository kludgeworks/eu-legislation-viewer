// SPDX-License-Identifier: MIT
@file:JvmName("LegalTextViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import org.jetbrains.compose.web.composeHtmlToString

/** The key of the renderer's storage, which each render of a legal text reuses. */
private const val KEY = "legal-text"

/** Returns [element] and everything in it as HTML, with no marker of hydration. */
public fun html(element: Element): String = composeHtmlToString(hydratable = false, key = KEY) { LegalText(element) }
