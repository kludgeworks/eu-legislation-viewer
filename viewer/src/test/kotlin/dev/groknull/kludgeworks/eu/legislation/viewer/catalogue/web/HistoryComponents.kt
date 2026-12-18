// SPDX-License-Identifier: MIT
@file:JvmName("HistoryComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HistoryPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render
import java.time.LocalDate

public fun journalLink(
    words: Words,
    href: String,
    journal: Publication.Journal?,
): String = render(words) { JournalLink(href, journal) }

public fun actStatus(
    words: Words,
    day: LocalDate,
    state: List<Message>,
    read: String,
): String = render(words) { ActStatus(day, state, read) }

public fun daysBetween(
    words: Words,
    first: LocalDate,
    day: LocalDate,
    said: Message,
    compare: String?,
): String = render(words) { DaysBetween(first, day, said, compare) }

public fun corrigenda(
    words: Words,
    corrigenda: List<HistoryPage.Corrigendum>,
): String = render(words) { Corrigenda(corrigenda) }

public fun amendingActs(
    words: Words,
    page: HistoryPage,
): String = render(words) { AmendingActs(page) }
