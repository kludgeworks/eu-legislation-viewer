// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import org.jetbrains.compose.web.attributes.AttrsScope

public fun AttrsScope<*>.hxGet(url: String) {
    attr("hx-get", url)
}

public fun AttrsScope<*>.hxTrigger(trigger: String) {
    attr("hx-trigger", trigger)
}

public fun AttrsScope<*>.hxTarget(selector: String) {
    attr("hx-target", selector)
}

public fun AttrsScope<*>.hxSelect(selector: String) {
    attr("hx-select", selector)
}

public fun AttrsScope<*>.hxSwap(swap: Swap) {
    attr("hx-swap", swap.value)
}

/** Writes `hx-push-url="true"`. */
public fun AttrsScope<*>.hxPushUrl() {
    attr("hx-push-url", "true")
}

/** Writes `hx-replace-url="true"`. */
public fun AttrsScope<*>.hxReplaceUrl() {
    attr("hx-replace-url", "true")
}

/** Writes `hx-boost:inherited="true"`. */
public fun AttrsScope<*>.hxBoostInherited() {
    attr("hx-boost:inherited", "true")
}

public fun AttrsScope<*>.sseConnect(url: String) {
    attr("hx-sse:connect", url)
}

public fun AttrsScope<*>.sseClose(event: String) {
    attr("hx-sse:close", event)
}

/** The swap modes used by the home and act lookup pages. */
public enum class Swap(
    public val value: String,
) {
    InnerHtml("innerHTML"),
    OuterHtml("outerHTML"),
}
