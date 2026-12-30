// SPDX-License-Identifier: MIT
@file:JvmName("HandbookComponents")

package dev.kludgeworks.eulaw.catalogue.web

import dev.kludgeworks.eulaw.catalogue.web.view.AboutPage
import dev.kludgeworks.eulaw.catalogue.web.view.HandbookContents
import dev.kludgeworks.eulaw.site.Words
import dev.kludgeworks.eulaw.site.render

public fun handbookContents(
    words: Words,
    contents: HandbookContents,
): String = render(words) { HandbookContents(contents) }

public fun aboutPage(
    words: Words,
    about: AboutPage,
): String = render(words) { About(about) }
