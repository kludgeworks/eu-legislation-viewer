// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import org.jetbrains.compose.web.attributes.AttrsScope

public fun AttrsScope<*>.hxTarget(selector: String) {
    attr("hx-target", selector)
}

public fun AttrsScope<*>.hxSelect(selector: String) {
    attr("hx-select", selector)
}

public fun AttrsScope<*>.hxSwap(swap: Swap) {
    attr("hx-swap", swap.value)
}

public fun AttrsScope<*>.hxPreserve() {
    attr("hx-preserve", "")
}

/** Writes `hx-push-url="true"`. */
public fun AttrsScope<*>.hxPushUrl() {
    attr("hx-push-url", "true")
}

/** Writes `hx-replace-url="true"`. */
public fun AttrsScope<*>.hxReplaceUrl() {
    attr("hx-replace-url", "true")
}

/** Writes the `hx-boost:inherited` attribute. */
public fun AttrsScope<*>.hxBoostInherited(value: String = "true") {
    attr("hx-boost:inherited", value)
}

/** The swap modes that the home, act lookup, notice, preparing, read, compare and amending pages use. */
public enum class Swap(
    public val value: String,
) {
    InnerHtml("innerHTML"),
    OuterHtml("outerHTML"),
    OuterMorph("outerMorph"),
}
