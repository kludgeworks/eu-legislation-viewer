// SPDX-License-Identifier: MIT
@file:JvmName("HandbookComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutPage
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

public fun handbookContents(
    words: Words,
    contents: HandbookContents,
): String = render(words) { HandbookContents(contents) }

public fun aboutPage(
    words: Words,
    about: AboutPage,
): String = render(words) { About(about) }
