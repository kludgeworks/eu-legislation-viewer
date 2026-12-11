// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.TagElement

/** Writes the `hx-get` attribute. */
public fun AttrsScope<*>.hxGet(url: String) {
    attr("hx-get", url)
}

/** Writes the `hx-target` attribute. */
public fun AttrsScope<*>.hxTarget(selector: String) {
    attr("hx-target", selector)
}

/** Writes the `hx-swap` attribute. */
public fun AttrsScope<*>.hxSwap(swap: Swap) {
    attr("hx-swap", swap.value)
}

/** Writes the `hx-trigger` attribute. */
public fun AttrsScope<*>.hxTrigger(trigger: String) {
    attr("hx-trigger", trigger)
}

/** Writes the `hx-select` attribute. */
public fun AttrsScope<*>.hxSelect(selector: String) {
    attr("hx-select", selector)
}

/** Writes the `hx-preserve` attribute. */
public fun AttrsScope<*>.hxPreserve() {
    attr("hx-preserve", "")
}

/** Writes the `hx-sse:connect` attribute. */
public fun AttrsScope<*>.sseConnect(url: String) {
    attr("hx-sse:connect", url)
}

/** Writes the `hx-sse:close` attribute. */
public fun AttrsScope<*>.sseClose(event: String) {
    attr("hx-sse:close", event)
}

/** Writes an `<hx-partial>` element with its target and swap mode. */
@Composable
public fun HxPartial(
    target: String,
    swap: Swap,
    content: @Composable () -> Unit,
): Unit =
    TagElement<HTMLElement>(
        "hx-partial",
        {
            hxTarget(target)
            hxSwap(swap)
        },
    ) { content() }
