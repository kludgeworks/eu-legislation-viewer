// SPDX-License-Identifier: MIT
@file:JvmName("CompareComponents")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.CompareView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render

public fun period(
    words: Words,
    compare: CompareView,
): String = render(words) { Period(compare) }
