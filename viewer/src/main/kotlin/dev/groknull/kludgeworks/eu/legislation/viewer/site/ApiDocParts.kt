// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLDListElement
import kotlinx.browser.dom.HTMLHeadingElement
import kotlinx.browser.dom.HTMLUListElement
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.DDescription
import org.jetbrains.compose.web.dom.DList
import org.jetbrains.compose.web.dom.DTerm
import org.jetbrains.compose.web.dom.H4
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

/** Writes the title of an aspect of a resource, for example "Members" or "Links". */
@Composable
public fun ApiAspect(
    title: String,
    attrs: AttrBuilderContext<HTMLHeadingElement>? = null,
) {
    H4({
        classes("aspect")
        attrs?.invoke(this)
    }) { Text(title) }
}

/** The inside of [ApiMembers]: only there can a member be written. */
public class ApiMembersScope internal constructor()

private val membersScope = ApiMembersScope()

/** Writes a list of members or links of the API. Each [ApiMember] in it has a name and what it means. */
@Composable
public fun ApiMembers(
    attrs: AttrBuilderContext<HTMLDListElement>? = null,
    content: @Composable ApiMembersScope.() -> Unit,
) {
    DList({
        classes("api-members")
        attrs?.invoke(this)
    }) { membersScope.content() }
}

/** Writes a member of the API: its [name], and what it means. The [id] is an anchor for links to it. */
@Composable
@Suppress("UnusedReceiverParameter") // the receiver limits a member to the inside of a list
public fun ApiMembersScope.ApiMember(
    name: String,
    id: String? = null,
    content: @Composable () -> Unit,
) {
    DTerm({
        classes("name")
        id?.let { this.id(it) }
    }) { Text(name) }
    DDescription({ classes("meaning") }) { content() }
}

/** The inside of [ApiValues]: only there can a value be written. */
public class ApiValuesScope internal constructor()

private val valuesScope = ApiValuesScope()

/** Writes a list of the values that a member can have. Each [ApiValue] in it is one value. */
@Composable
public fun ApiValues(
    attrs: AttrBuilderContext<HTMLUListElement>? = null,
    content: @Composable ApiValuesScope.() -> Unit,
) {
    Ul({
        classes("values")
        attrs?.invoke(this)
    }) { valuesScope.content() }
}

/** Writes one value of a member and what it means. */
@Composable
@Suppress("UnusedReceiverParameter") // the receiver limits a value to the inside of a list
public fun ApiValuesScope.ApiValue(content: @Composable () -> Unit) {
    Li { content() }
}
