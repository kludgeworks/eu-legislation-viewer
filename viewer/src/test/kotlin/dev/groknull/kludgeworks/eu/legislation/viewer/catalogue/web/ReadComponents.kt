// SPDX-License-Identifier: MIT
@file:JvmName("ReadComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FailureView
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ReadingCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

public fun readingCard(
    words: Words,
    reading: ReadingCard,
): String = render(words) { ReadingCard(reading) }

public fun failurePanel(
    words: Words,
    failure: FailureView,
): String = render(words) { FailurePanel(failure) }
