// SPDX-License-Identifier: MIT
@file:JvmName("ProvisionHistoryView")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Ul

/** Writes the link at the mark of an amending act. */
@Composable
internal fun HistoryTag(
    address: ActDetailAddress,
    detail: ActDetail?,
) {
    val label = said("act.history.open")
    val language = LocalViewerLanguage.current
    A(address.href(), {
        id(address.opener)
        classes("tag")
        viewerLanguage(language)
        ariaLabel(label)
        opens(address)
    }) {}
    DetailSlot(address, detail, historyMark = true)
}

/** Writes one line per amending act that changed the provision. */
@Composable
internal fun ProvisionHistory(detail: ActDetail.History) {
    val history = detail.history
    val citation = cited(history.citation())
    val heading = Message.of("act.history.of").with("provision", citation)
    val label = said(heading)
    Section({
        classes("provision-history")
        tabIndex(-1)
        attr("data-act-detail", "")
        ariaLabel(label)
    }) {
        H2({ classes("history-title") }) { Say(heading) }
        Ul({ classes("history-entries") }) {
            for (entry in history.changes()) {
                val address = detail.address.copy(amendment = entry.reference().act())
                Li {
                    A(address.href(), { opens(address) }) {
                        val modifications = entry.modifications().map { said(modificationKey(it)) }
                        val act = entry.reference().cited()
                        if (modifications.isEmpty()) {
                            Say(Message.of("act.history.act").with("act", act))
                        } else {
                            Say(
                                Message
                                    .of("act.change.made")
                                    .with("act", act)
                                    .with("what", modifications)
                                    .with("provision", entry.holder()?.let { cited(it) } ?: citation),
                            )
                        }
                        Applies(entry.applicability(), act)
                    }
                }
            }
        }
        CloseDetail(detail.address)
    }
}
