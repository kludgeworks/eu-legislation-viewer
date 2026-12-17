// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import org.commonmark.node.Code
import org.commonmark.node.Link
import org.commonmark.node.Node
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.parser.IncludeSourceSpans
import org.commonmark.parser.Parser
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Text
import org.commonmark.node.Text as MarkdownText

// Only paragraphs: a line that starts with "- ", "1. ", "#" or ">" is text. The source spans of the
// inlines tell a link (it starts with "[") from an autolink (it starts with "<").
private val inlineOnly: Parser =
    Parser
        .builder()
        .enabledBlockTypes(emptySet())
        .includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES)
        .build()

// The whitespace of CommonMark at the edge of a paragraph: a no-break space is text.
private const val EDGE_WHITESPACE = " \t\r\n"

/**
 * Writes one run of prose from [markdown], inline content only. The syntax is that of CommonMark:
 * a code span (`` `name` ``) is [Mono], a link (`[text](#anchor)`) is a link, and a link around
 * one code span only is [MonoLink]. A line break is one space. Backslash escapes and entities are
 * those of CommonMark. Spaces, tabs and line breaks at an edge of [markdown] are one space if they
 * have no line break, else nothing. Any other syntax fails: an autolink (`<https://example.org>`),
 * a link with a title, an empty text or an empty destination, more than one paragraph, and a
 * backtick or `](` in the text, also when it is escaped or written as an entity.
 */
@Composable
public fun Prose(markdown: String) {
    val paragraph = paragraphOf(markdown)
    if (spaceAt(markdown.takeWhile { it in EDGE_WHITESPACE })) Text(" ")
    children(paragraph).forEach { Inline(it, markdown) }
    if (spaceAt(markdown.takeLastWhile { it in EDGE_WHITESPACE })) Text(" ")
}

private fun paragraphOf(markdown: String): Paragraph {
    val document = inlineOnly.parse(markdown)
    val only = document.firstChild
    require(only is Paragraph && only.next == null) {
        "Prose must be one paragraph, not ${children(document).map { it.javaClass.simpleName }.toList()}: \"$markdown\""
    }
    return only
}

private fun spaceAt(edge: String): Boolean = edge.isNotEmpty() && '\n' !in edge

private fun children(node: Node): Sequence<Node> = generateSequence(node.firstChild) { it.next }

@Composable
private fun Inline(
    node: Node,
    markdown: String,
) {
    if (node !is Link) return Plain(node, markdown)
    require(markdown[node.sourceSpans.first().inputIndex] == '[') { "Prose has an autolink: \"$markdown\"" }
    require(node.title == null) { "Prose has a link with a title: \"$markdown\"" }
    require(node.firstChild != null && node.destination.isNotEmpty()) {
        "Prose has a link with no text or no destination: \"$markdown\""
    }
    val code = node.firstChild
    if (code is Code && code.next == null) {
        MonoLink(node.destination, code.literal)
    } else {
        A(node.destination) { children(node).forEach { Plain(it, markdown) } }
    }
}

@Composable
private fun Plain(
    node: Node,
    markdown: String,
) {
    when (node) {
        is MarkdownText -> Text(closed(node.literal, markdown))
        is Code -> Mono(node.literal)
        is SoftLineBreak -> Text(" ")
        else -> throw IllegalArgumentException("Prose does not allow ${node.javaClass.simpleName}: \"$markdown\"")
    }
}

private fun closed(
    literal: String,
    markdown: String,
): String {
    require('`' !in literal && "](" !in literal) { "Prose has an unclosed code span or link: \"$markdown\"" }
    return literal
}
