// SPDX-License-Identifier: MIT
@file:JvmName("LegalTextViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import org.jetbrains.compose.web.composeHtmlToString

/** Renders [elements] in order in the given [parent] context, without hydration markers. */
public fun html(
    elements: List<Element>,
    parent: String?,
    images: ImageBinding?,
    deletedImages: ImageBinding?,
): String =
    renderHtml(ImageBindings(images, deletedImages), null) {
        elements.forEach { Dispatched(it, parent) }
    }

/** Returns whether [name] has a writer outside a specific parent. */
public fun renders(name: String): Boolean = how(null, name) != null

/** Formats [number] with the legal text's thousands separators. */
@JvmName("thousands")
public fun formatThousands(number: String): String = thousands(number)

/** Image bindings for the [current] and [deleted] sides of the render. */
public class ImageBindings(
    public val current: ImageBinding?,
    public val deleted: ImageBinding?,
)

/** A hooked [occurrence] and whether it uses the comparison's deleted side. */
public class Hole(
    public val occurrence: Element,
    public val deletedSide: Boolean,
)

/** HTML [parts] with one of the [holes] between each pair of parts. */
public class Holed(
    public val parts: List<String>,
    public val holes: List<Hole>,
) {
    init {
        require(parts.size == holes.size + 1)
    }
}

/**
 * Renders HTML in [parent] with a hole for each occurrence whose eId is in [holes].
 * With [asItself], the first element uses its own writer and descendants can still leave holes.
 * The bridge fills each hole after this composition has finished.
 * PR 2 removes this API with the comparison's JTE bridge.
 */
public fun holed(
    elements: List<Element>,
    parent: String?,
    asItself: Boolean,
    imageBindings: ImageBindings,
    holes: Set<String>,
): Holed {
    val renderHoles = Holes(holes)
    val rendered =
        renderHtml(imageBindings, renderHoles) {
            elements.forEachIndexed { index, element ->
                Dispatched(element, parent, asItself = asItself && index == 0)
            }
        }
    // The text of the law is escaped, so it cannot produce this marker.
    val parts = rendered.split("<$LEGAL_HOLE_TAG></$LEGAL_HOLE_TAG>")
    return Holed(parts, renderHoles.found.toList())
}

private fun renderHtml(
    imageBindings: ImageBindings,
    holes: Holes?,
    content: @Composable () -> Unit,
): String =
    composeHtmlToString(hydratable = false) {
        CompositionLocalProvider(
            LocalImageBinding provides imageBindings.current,
            LocalDeletedImageBinding provides imageBindings.deleted,
            LocalHoles provides holes,
            content = content,
        )
    }
