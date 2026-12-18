// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

/** How to write an element. */
internal sealed interface How

/** Writes an element according to [row]. */
internal class ByRow(
    val row: Rows.Row,
) : How

/**
 * Uses [content] to write the element at [path]. The path can be an element name such as
 * `list` or include a prefix or parent as in `diff/del` and `rowGroup/num`.
 */
internal class OwnElement(
    val path: String,
    val content: @Composable (Element) -> Unit,
) : How

/** Registers the composables by path and checks for conflicts when the registry initializes. */
internal val ownElements: Map<String, OwnElement> =
    register(
        textElements + imageElements + occurrenceElements + footnoteElements +
            deletionElements + tableElements + diffElements + articleElements,
    )

private fun register(elements: List<OwnElement>): Map<String, OwnElement> =
    buildMap {
        for (element in elements) {
            check(Rows.of(element.path) == null) { "A row and a composable for ${element.path}" }
            check(put(element.path, element) == null) { "Two composables for ${element.path}" }
        }
    }

private val chosen = ConcurrentHashMap<Pair<String?, String>, Optional<How>>()

/** Looks up [name] in [parent] first, then by name alone. Keeps the result, even if absent. */
internal fun how(
    parent: String?,
    name: String,
): How? =
    chosen
        .computeIfAbsent(parent to name) { (parent, name) ->
            val path = name.replace(':', '/')
            val inParent = parent?.let { "${it.replace(':', '/')}/$path" }
            Optional.ofNullable(inParent?.let(::at) ?: at(path))
        }.orElse(null)

private fun at(path: String): How? = Rows.of(path)?.let(::ByRow) ?: ownElements[path]
