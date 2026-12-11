// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import org.jetbrains.compose.web.attributes.AttrsScope

/** Writes the `aria-label` attribute. */
public fun AttrsScope<*>.ariaLabel(label: String) {
    attr("aria-label", label)
}

/** Writes the `aria-pressed` attribute. */
public fun AttrsScope<*>.ariaPressed(pressed: Boolean) {
    attr("aria-pressed", pressed.toString())
}

/** Writes the `aria-current` attribute. */
public fun AttrsScope<*>.ariaCurrent(value: String) {
    attr("aria-current", value)
}

/** Writes `aria-hidden="true"`. */
public fun AttrsScope<*>.ariaHidden() {
    attr("aria-hidden", "true")
}

/** Writes the `role` attribute. */
public fun AttrsScope<*>.role(role: String) {
    attr("role", role)
}

/** Writes the named `data-*` attribute. */
public fun AttrsScope<*>.data(
    name: String,
    value: String,
) {
    attr("data-$name", value)
}
