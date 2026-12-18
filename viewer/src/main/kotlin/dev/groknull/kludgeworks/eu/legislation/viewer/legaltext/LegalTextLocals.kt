// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId

/** The images of this subtree's text, or null when images render as spans. */
internal val LocalImageBinding: ProvidableCompositionLocal<ImageBinding?> = staticCompositionLocalOf { null }

/** The images of the earlier text for deleted parts of a comparison. */
internal val LocalDeletedImageBinding: ProvidableCompositionLocal<ImageBinding?> = staticCompositionLocalOf { null }

internal val LocalHoles: ProvidableCompositionLocal<Holes?> = staticCompositionLocalOf { null }

/** The occurrences, by eId, that a caller writes in another way. */
internal val LocalInstead: ProvidableCompositionLocal<Map<String, @Composable (Element) -> Unit>> =
    staticCompositionLocalOf { emptyMap() }

internal val LocalDeletedSide: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/** The eIds hooked by the JTE bridge and the holes in the order they are written. */
internal class Holes(
    val eIds: Set<String>,
) {
    val found = mutableListOf<Hole>()
}

/** The source [text], the names of its image [files], and the image URL [version]. */
public class ImageBinding(
    public val text: TextId,
    public val files: Set<String>,
    public val version: String?,
)
