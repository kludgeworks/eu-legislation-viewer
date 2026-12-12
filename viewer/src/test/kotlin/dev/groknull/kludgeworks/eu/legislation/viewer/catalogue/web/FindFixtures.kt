// SPDX-License-Identifier: MIT
@file:JvmName("FindFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FindView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame

/** Renders the page Find with [view]: the field, and the answer to what the reader typed. */
public fun findPage(
    frame: Frame,
    view: FindView,
): String = find(frame, view).render()
