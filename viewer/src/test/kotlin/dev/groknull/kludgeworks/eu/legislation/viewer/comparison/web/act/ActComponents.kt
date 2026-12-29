// SPDX-License-Identifier: MIT
@file:JvmName("ActComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.act

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ActDetail
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.Languages
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.NoPage
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.NotAnswered
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ReadyText
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.TheAct
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

/** Writes the place The act of [page] at [address], with [text] when it is ready and the open [detail]. */
public fun theAct(
    words: Words,
    address: ActAddress,
    page: ActPage,
    text: ReadyText?,
    detail: ActDetail?,
): String = render(words) { TheAct(address, page, text, detail) }

/** Writes the list of the languages of [page] for the site bar. */
public fun languages(
    words: Words,
    address: ActAddress,
    page: ActPage,
): String = render(words) { Languages(address, page.languages()) }

/** Writes the page for an address that has no page, with the words of [key]. */
public fun noPage(
    words: Words,
    key: String,
): String = render(words) { NoPage(key) }

/** Writes the page for an act that the Publications Office did not tell about in time. */
public fun notAnswered(
    words: Words,
    again: String,
): String = render(words) { NotAnswered(again) }
