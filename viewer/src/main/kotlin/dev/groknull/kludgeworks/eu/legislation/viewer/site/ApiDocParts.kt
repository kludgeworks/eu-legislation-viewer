// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.DDescription
import org.jetbrains.compose.web.dom.DList
import org.jetbrains.compose.web.dom.DTerm
import org.jetbrains.compose.web.dom.H4
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

/** Writes inline text in monospace. */
@Composable
public fun Mono(
    text: String,
    attrs: AttrBuilderContext<HTMLElement>? = null,
) {
    Span(attrs = {
        classes("mono")
        attrs?.invoke(this)
    }) { Text(text) }
}

/** Writes a link in monospace. */
@Composable
public fun MonoLink(
    href: String,
    text: String,
) {
    A(href, attrs = { classes("mono") }) { Text(text) }
}

/** Writes a heading within a resource section. */
@Composable
public fun ApiAspect(title: String) {
    H4(attrs = { classes("aspect") }) { Text(title) }
}

/** The receiver for members of an [ApiMembers] list. */
public class ApiMembersScope internal constructor()

private val membersScope = ApiMembersScope()

/** Writes a list of members or links. */
@Composable
public fun ApiMembers(content: @Composable ApiMembersScope.() -> Unit) {
    DList(attrs = { classes("api-members") }) { membersScope.content() }
}

/** Writes a member's name and what it means. */
@Composable
@Suppress("UnusedReceiverParameter") // The receiver scopes the member to a list.
public fun ApiMembersScope.ApiMember(
    name: String,
    id: String? = null,
    content: @Composable () -> Unit,
) {
    DTerm(attrs = {
        classes("name")
        id?.let { this.id(it) }
    }) { Text(name) }
    DDescription(attrs = { classes("meaning") }) { content() }
}

/** Writes a list of values, with one list item per value. */
@Composable
public fun ApiValues(content: @Composable () -> Unit) {
    Ul(attrs = { classes("values") }) { content() }
}
