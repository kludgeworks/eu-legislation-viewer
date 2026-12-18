// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ReadPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxBoostInherited
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxGet
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSelect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSwap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTarget
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTrigger
import dev.groknull.kludgeworks.eu.legislation.viewer.site.sseClose
import dev.groknull.kludgeworks.eu.legislation.viewer.site.sseConnect
import org.jetbrains.compose.web.dom.Div

@Composable
internal fun Read(page: ReadPage.Prepared) {
    Div(attrs = {
        id("page")
        classes("act-page")
        if (page.arrived()) data("arrived", "true")
        data("view", "read")
        hxBoostInherited("target:#page select:#page swap:outerMorph")
    }) {
        Skeletons()
        Masthead(page.masthead())
        page.arriving()?.let { Arriving(it) }
        page.stream()?.let { ReadStream(it, page.self()) }
        ReadingCard(page.card())
        when (val text = page.text()) {
            is ReadPage.TextRegion.Ready -> TextReady(text)
            is ReadPage.TextRegion.Failed -> TextFailed(text.failure())
            is ReadPage.TextRegion.Arriving -> TextArriving()
        }
    }
}

@Composable
private fun ReadStream(
    stream: String,
    self: String,
) {
    Div(attrs = {
        sseConnect(stream)
        sseClose("done")
        hxGet(self)
        hxTrigger("render, done")
        hxTarget("#page")
        hxSelect("#page")
        hxSwap(Swap.OuterMorph)
        attr("hidden", "")
    }) {}
}
