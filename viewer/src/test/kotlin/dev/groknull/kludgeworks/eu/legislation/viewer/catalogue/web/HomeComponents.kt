// SPDX-License-Identifier: MIT
@file:JvmName("HomeComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HomePage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

public fun findAct(
    words: Words,
    typed: String,
    examples: Message,
): String = render(words) { FindAct(typed, examples) }

public fun looking(
    words: Words,
    line: Message,
): String = render(words) { Looking(line) }

public fun searchResults(
    words: Words,
    results: HomePage.Results,
): String = render(words) { SearchResults(results) }

public fun homePage(
    words: Words,
    home: HomePage,
): String = render(words) { Home(home) }
