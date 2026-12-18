// SPDX-License-Identifier: MIT
@file:JvmName("ControlsComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ControlsView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

public fun controls(
    words: Words,
    differences: DifferencesView,
    views: List<ControlsView.ViewLink>,
    legend: ControlsView.Legend,
): String = render(words) { Controls(differences, views, legend) }
