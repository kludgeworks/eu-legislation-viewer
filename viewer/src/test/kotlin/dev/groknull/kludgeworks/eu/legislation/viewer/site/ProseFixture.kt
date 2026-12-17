// SPDX-License-Identifier: MIT
@file:JvmName("ProseFixture")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

/** Renders one run of prose from [markdown] with the words of the viewer. */
public fun prose(
    words: Words,
    markdown: String,
): String = render(words) { Prose(markdown) }
