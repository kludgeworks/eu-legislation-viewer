// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId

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
