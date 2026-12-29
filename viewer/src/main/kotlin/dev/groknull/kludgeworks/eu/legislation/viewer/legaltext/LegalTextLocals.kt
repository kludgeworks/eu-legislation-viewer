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

/** The occurrences, by eId, that a caller writes in another way. */
internal val LocalInstead: ProvidableCompositionLocal<Map<String, @Composable (Element) -> Unit>> =
    staticCompositionLocalOf { emptyMap() }

/** The source [text], the names of its image [files], and the image URL [version]. */
public class ImageBinding(
    public val text: TextId,
    public val files: Set<String>,
    public val version: String?,
)

/** Writes the sign of the numbered change; null outside the page of an act. */
internal val LocalChangeSign: ProvidableCompositionLocal<(@Composable (Int) -> Unit)?> =
    staticCompositionLocalOf { null }

/**
 * Gives the control that opens the history of a provision, in place of its first tag. The key is
 * the path of the provision: its eId, `deleted/` and the eId for a kept deletion, or `title`.
 */
internal val LocalHistoryTag: ProvidableCompositionLocal<((String) -> (@Composable () -> Unit)?)?> =
    staticCompositionLocalOf { null }

/** True where the text is a copy: an excerpt or earlier content keeps no eId, so the live anchors stay unique. */
internal val LocalOmitSourceIds: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }
