// SPDX-License-Identifier: MIT
@file:JvmName("ApiExampleFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

/** Writes the example as a card. */
public fun apiExample(
    words: Words,
    example: ApiExample,
): String = render(words) { ApiExampleCard(example) }
