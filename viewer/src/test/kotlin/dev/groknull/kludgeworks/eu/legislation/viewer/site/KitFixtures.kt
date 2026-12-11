// SPDX-License-Identifier: MIT
@file:JvmName("KitFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Text

/** Writes an htmx partial and an element with all the htmx and SSE attributes. */
public fun htmx(
    words: Words,
    swap: Swap,
): String =
    render(words) {
        HxPartial("#notice", swap) {
            Div(
                attrs = {
                    id("notice")
                    hxGet("/notice")
                    hxTarget("closest aside")
                    hxSwap(Swap.OuterMorph)
                    hxTrigger("load")
                    hxSelect("#message")
                    hxPreserve()
                    sseConnect("/events")
                    sseClose("done")
                },
            ) {
                Text("Notice")
            }
        }
    }

/** Writes an element with all the ARIA, role, and data attributes. */
public fun attrs(words: Words): String =
    render(words) {
        Div(
            attrs = {
                ariaLabel("Text & dates")
                ariaPressed(false)
                ariaCurrent("page")
                ariaHidden()
                role("group")
                data("text-kind", "summary")
            },
        ) {
            Text("Summary")
        }
    }

/** Writes one of each HTML element supplied by the site. */
public fun html(words: Words): String =
    render(words) {
        Details(attrs = { id("changes") }) {
            Summary { Text("Changes") }
            Figure(attrs = { classes("entry") }) {
                Figcaption { Text("Publication") }
                Time(attrs = { attr("datetime", "2026-12-11") }) { Text("11 December") }
                Strong { Text("Corrected") }
                Del { Text("Pending") }
                U { Text("Show") }
            }
        }
    }

/** Writes a page contents element with a class and text. */
public fun elements(words: Words): String =
    render(words) {
        PageContents(attrs = { classes("beside") }) {
            Text("Contents")
        }
    }
