// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import java.util.concurrent.ConcurrentHashMap

/** How an element is written: by a row of [Rows], or by its own composable. */
internal sealed interface How

/** An element with no logic: [row] says what it is in HTML. */
internal class ByRow(
    val row: Rows.Row,
) : How

/**
 * An element with logic, at [path]: its name (`list`), or the name of its parent, a slash and its
 * name (`rowGroup/num`). A prefix is a folder: `diff:del` is `diff/del`.
 */
internal sealed interface OwnElement : How {
    val path: String
}

/** An element that [content] writes. */
internal class Ported(
    override val path: String,
    val content: @Composable (Element) -> Unit,
) : OwnElement

/** An element that has a jte template and no composable yet: [unit] writes it. To write it fails. */
internal class NotPorted(
    override val path: String,
    val unit: String,
) : OwnElement

/**
 * The elements with logic, by path. Each list is in its own file, so that the unit that ports a
 * group changes only that file.
 */
internal val ownElements: Map<String, OwnElement> =
    joined(
        textElements,
        tableElements,
        footnoteElements,
        occurrenceElements,
        deletionElements,
        diffElements,
    )

private fun joined(vararg groups: List<OwnElement>): Map<String, OwnElement> {
    val joined = HashMap<String, OwnElement>()
    for (element in groups.asList().flatten()) {
        check(joined.put(element.path, element) == null) { "Two composables for ${element.path}" }
        check(Rows.of(element.path) == null) { "A row and a composable for ${element.path}" }
    }
    return joined
}

/**
 * How each element name is written, by the name of its parent ("" for none), as [how] chose. An
 * unknown element is not kept: it fails.
 */
private val chosen = ConcurrentHashMap<String, ConcurrentHashMap<String, How?>>()

/**
 * Returns how the element [name] is written in [parent], or null if it has no row and no composable.
 * As XSLT templates match: the row or the composable of the element in its parent first, then the
 * row or the composable of the element. It keeps each choice: a text has few pairs of names.
 */
internal fun how(
    parent: String?,
    name: String,
): How? =
    chosen
        .computeIfAbsent(name) { ConcurrentHashMap() }
        .computeIfAbsent(parent.orEmpty()) { choose(parent, name) }

private fun choose(
    parent: String?,
    name: String,
): How? {
    val path = path(name)
    val inParent = parent?.let { path(it) + "/" + path }
    return inParent?.let { at(it) } ?: at(path)
}

/** Returns the row or the composable at [path], or null if it has neither. */
private fun at(path: String): How? = Rows.of(path)?.let { ByRow(it) } ?: ownElements[path]

/** Returns the name of an element as a path: `p` stays `p`, and `m:mi` is `m/mi`. */
private fun path(name: String): String = name.replace(':', '/')
