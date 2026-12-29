// SPDX-License-Identifier: MIT
@file:JvmName("LegalTextApi")

package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import org.jetbrains.compose.web.composeHtmlToString

/**
 * Gives all the legal text in [content] the [images] of the text and of the earlier text, for
 * deleted parts. Each occurrence whose eId is a key of [instead] is written by its entry.
 */
@Composable
public fun LegalTextScope(
    images: ImageBindings,
    instead: Map<String, @Composable (Element) -> Unit> = emptyMap(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalImageBinding provides images.current,
        LocalDeletedImageBinding provides images.deleted,
        LocalInstead provides instead,
        content = content,
    )
}

/** Writes [element] with everything in it; an occurrence in the scope's instead by its entry. */
@Composable
public fun LegalElement(element: Element) {
    Dispatched(element, parent = null)
}

/** Writes [element] with its own writer also when it is in instead; what is in it still follows instead. */
@Composable
public fun LegalElementAsIs(element: Element) {
    Dispatched(element, parent = null, asItself = true)
}

/** Gives the legal text in [content] the images of the earlier text. */
@Composable
public fun OnDeletedSide(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalImageBinding provides LocalDeletedImageBinding.current, content = content)
}

/** Writes the later text with edits in position and the sign of each numbered change. */
@Composable
public fun LegalTextWithChanges(
    element: Element,
    images: ImageBinding?,
    deletedImages: ImageBinding?,
    historyTag: ((String) -> (@Composable () -> Unit)?)? = null,
    changeSign: @Composable (Int) -> Unit,
) {
    CompositionLocalProvider(
        LocalImageBinding provides images,
        LocalDeletedImageBinding provides deletedImages,
        LocalChangeSign provides changeSign,
        LocalHistoryTag provides historyTag,
    ) {
        LegalText(element)
    }
}

/** Writes the wording of one side of a change, with the images of its text. */
@Composable
public fun LegalExcerpt(
    element: Element,
    images: ImageBinding?,
) {
    CompositionLocalProvider(LocalOmitSourceIds provides true, LocalImageBinding provides images) {
        LegalText(element)
    }
}

/** Returns [elements] as HTML with [images], on the deleted side when [deleted]. */
public fun legalHtml(
    elements: List<Element>,
    images: ImageBindings,
    deleted: Boolean,
): String =
    composeHtmlToString(hydratable = false) {
        val all: @Composable () -> Unit = { elements.forEach { LegalElement(it) } }
        LegalTextScope(images) { if (deleted) OnDeletedSide(all) else all() }
    }
