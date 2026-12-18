// SPDX-License-Identifier: MIT
@file:JvmName("NoticeViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.NoticeView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.HxPartial
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteFragmentText
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.P

public fun notice(
    words: Words,
    notice: NoticeView,
): String = siteFragmentText(words) { HxPartial("#notice", Swap.OuterHtml) { Notice(notice) } }

@Composable
private fun Notice(notice: NoticeView) {
    Div({
        id("notice")
        classes("arriving")
        role("status")
    }) { P(attrs = { classes("said") }) { Say(notice.notice()) } }
}
