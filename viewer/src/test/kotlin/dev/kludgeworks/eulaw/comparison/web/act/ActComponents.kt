// SPDX-License-Identifier: MIT
@file:JvmName("ActComponents")

package dev.kludgeworks.eulaw.comparison.web.act

import dev.kludgeworks.eulaw.catalogue.ActAddress
import dev.kludgeworks.eulaw.comparison.ActPage
import dev.kludgeworks.eulaw.comparison.web.ActDetail
import dev.kludgeworks.eulaw.comparison.web.Languages
import dev.kludgeworks.eulaw.comparison.web.NoPage
import dev.kludgeworks.eulaw.comparison.web.NotAnswered
import dev.kludgeworks.eulaw.comparison.web.ReadyText
import dev.kludgeworks.eulaw.comparison.web.TheAct
import dev.kludgeworks.eulaw.site.Words
import dev.kludgeworks.eulaw.site.render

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
