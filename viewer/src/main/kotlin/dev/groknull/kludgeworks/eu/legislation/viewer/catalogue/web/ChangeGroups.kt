// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AmendingPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaCurrent
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

@Composable
internal fun ChangeGroups(groups: List<AmendingPage.Group>) {
    val label = said("amending.groups.label")
    Nav({
        classes("change-groups")
        ariaLabel(label)
    }) {
        for ((index, group) in groups.withIndex()) {
            if (index > 0) Text(" ")
            A(
                href = group.href(),
                attrs = {
                    classes("group")
                    group.tone()?.let { data("tone", it) }
                    if (group.on()) ariaCurrent("true")
                },
            ) {
                Say(group.label())
                Span(attrs = { classes("count") }) { Text(group.count().toString()) }
            }
        }
    }
}
