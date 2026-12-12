// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId

/**
 * What a page writes in the place of an occurrence. It gets the occurrence, and `asIs`, which writes
 * an element as it is with no override, its children by the normal dispatch.
 */
public typealias OccurrenceOverride = @Composable (occurrence: Element, asIs: @Composable (Element) -> Unit) -> Unit

/** The overrides of the occurrences in this subtree, by eId. A comparison provides them; none by default. */
public val LocalOccurrenceOverrides: ProvidableCompositionLocal<Map<String, OccurrenceOverride>> =
    staticCompositionLocalOf { emptyMap() }

/** Whether this subtree is what a comparison deleted. False by default. */
public val LocalDeleted: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/** The images of the text of this subtree. Null by default: no image is bound, and an image is a span. */
public val LocalImageBinding: ProvidableCompositionLocal<ImageBinding?> = staticCompositionLocalOf { null }

/**
 * The images of the text that the deleted parts of a comparison come from. Null by default: a
 * deleted image is then a span.
 */
public val LocalDeletedImageBinding: ProvidableCompositionLocal<ImageBinding?> = staticCompositionLocalOf { null }

/**
 * The images of one text: the [text], the names of its image [files], and the [version] of the
 * images, for their addresses. The page resolves it before it composes.
 */
public class ImageBinding(
    public val text: TextId,
    public val files: Set<String>,
    public val version: String?,
)
