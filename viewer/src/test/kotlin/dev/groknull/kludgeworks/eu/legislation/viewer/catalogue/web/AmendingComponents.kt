// SPDX-License-Identifier: MIT
@file:JvmName("AmendingComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AmendingPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render
import java.time.LocalDate

public fun amendingStatus(
    words: Words,
    day: LocalDate,
    state: List<Message>,
    clause: AmendingPage.Clause?,
): String = render(words) { AmendingStatus(day, state, clause) }

public fun changeGroups(
    words: Words,
    groups: List<AmendingPage.Group>,
): String = render(words) { ChangeGroups(groups) }

public fun changeSequence(
    words: Words,
    sequence: AmendingPage.Sequence,
    open: Boolean,
): String = render(words) { ChangeSequence(sequence, open) }
