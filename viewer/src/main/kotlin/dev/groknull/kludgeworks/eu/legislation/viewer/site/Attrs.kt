// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import org.jetbrains.compose.web.attributes.AttrsScope

/** Writes the `role` attribute. */
public fun AttrsScope<*>.role(role: String) {
    attr("role", role)
}

/** Writes the `aria-label` attribute. */
public fun AttrsScope<*>.ariaLabel(label: String) {
    attr("aria-label", label)
}

/** Writes the `aria-labelledby` attribute. */
public fun AttrsScope<*>.ariaLabelledBy(id: String) {
    attr("aria-labelledby", id)
}

/** Writes `aria-hidden="true"`. */
public fun AttrsScope<*>.ariaHidden() {
    attr("aria-hidden", "true")
}

/** Writes the `aria-pressed` attribute. */
public fun AttrsScope<*>.ariaPressed(pressed: Boolean) {
    attr("aria-pressed", pressed.toString())
}

/** Writes the `aria-current` attribute. */
public fun AttrsScope<*>.ariaCurrent(value: String) {
    attr("aria-current", value)
}

/** Writes `aria-disabled="true"`. */
public fun AttrsScope<*>.ariaDisabled() {
    attr("aria-disabled", "true")
}

/** Writes `aria-busy="true"`. */
public fun AttrsScope<*>.ariaBusy() {
    attr("aria-busy", "true")
}

public fun AttrsScope<*>.ariaLive(value: String) {
    attr("aria-live", value)
}

public fun AttrsScope<*>.data(
    name: String,
    value: String,
) {
    attr("data-$name", value)
}
