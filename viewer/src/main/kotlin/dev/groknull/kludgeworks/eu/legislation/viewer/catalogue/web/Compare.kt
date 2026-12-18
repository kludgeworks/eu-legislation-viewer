// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ComparePage
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ComparePage.Changes
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Noscript
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaBusy
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxBoostInherited
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxGet
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSwap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTrigger
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.I
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section

@Composable
internal fun Compare(page: ComparePage.Prepared) {
    Div(attrs = {
        id("page")
        classes("act-page")
        if (page.arrived()) data("arrived", "true")
        data("view", page.view() ?: "differences")
        hxBoostInherited("target:#page select:#page swap:outerHTML")
    }) {
        Skeletons()
        Masthead(page.masthead())
        page.arriving()?.let { Arriving(it) }
        val compare = page.compare()
        Period(compare)
        when (val changes = page.changes()) {
            is Changes.Loading -> LoadingDifferences(changes)
            is Changes.Same -> SameVersion(changes)
            is Changes.Failed -> TextFailed(changes.failure())
            is Changes.Arriving -> TextArriving()
        }
        if (compare.steps().isNotEmpty()) CompareSteps(compare)
    }
}

@Composable
private fun LoadingDifferences(loading: Changes.Loading) {
    val differences = loading.differences()
    Div(attrs = {
        id("text")
        classes("text-slot")
        hxGet(differences)
        hxTrigger("load")
        hxSwap(Swap.InnerHtml)
    }) {
        Div(attrs = {
            classes("loading-part")
            role("status")
            ariaBusy()
        }) {
            P(attrs = { classes("visually-hidden") }) { Say(loading.said()) }
            Div(attrs = { classes("bar") }) {}
            DifferencesSkeleton()
        }
        Noscript { P { A(differences) { Say("compare.differences") } } }
    }
}

@Composable
private fun DifferencesSkeleton() {
    Div(attrs = {
        classes("skeleton")
        data("shape", "noted")
        ariaHidden()
    }) {
        repeat(2) {
            I(attrs = { classes("line", "short") }) {}
            B(attrs = { classes("block") }) {}
            I(attrs = { classes("line") }) {}
        }
    }
}

@Composable
private fun SameVersion(same: Changes.Same) {
    Section(attrs = {
        classes("same-version")
        role("status")
    }) {
        P { Say("compare.same") }
        P(attrs = { classes("actions") }) {
            A(same.read(), attrs = {
                classes("button")
                data("view", "read")
            }) { Say(same.reading()) }
        }
    }
}
