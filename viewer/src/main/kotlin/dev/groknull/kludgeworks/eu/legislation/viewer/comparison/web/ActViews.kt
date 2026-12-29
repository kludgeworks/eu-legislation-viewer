// SPDX-License-Identifier: MIT
@file:JvmName("ActViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.DeferredScript
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ModuleScript
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.SiteBar
import dev.groknull.kludgeworks.eu.legislation.viewer.site.SiteTitle
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteFragment
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.P
import org.springframework.experimental.compose.servlet.ComposeHtml
import java.util.Locale

/**
 * Returns the page of an act at [address], in the frame of the request: the [page] that the read
 * model gives, and its [text] when the texts are ready. A page whose texts are being prepared also
 * has the server-sent events of htmx, for the progress.
 */
public fun act(
    frame: Frame,
    address: ActAddress,
    page: ActPage,
    text: ReadyText?,
    detail: ActDetail?,
): ComposeHtml {
    val interfaceTag = frame.words().language()
    val interfaceLanguage =
        if (interfaceTag == Words.PSEUDO) interfaceTag else Locale.forLanguageTag(interfaceTag).language
    val textLanguage = address.language().iso().takeUnless { it == interfaceLanguage }
    return siteDocument(
        frame,
        page.title()?.let { SiteTitle(it, textLanguage) } ?: SiteTitle(frame.words().text("site.name")),
        head = {
            if (page.texts() is ActPage.Preparing) DeferredScript(frame.assets().htmxSse())
            ModuleScript(frame.assets().actDetail())
            ModuleScript(frame.assets().actSteps())
        },
        bar = {
            ActSkipLinks(hasOutline = page.outline().isNotEmpty())
            SiteBar(frame)
            Languages(address, page.languages())
        },
    ) { TheAct(address, page, text, detail, textLanguage) }
}

/** Returns the words of the progress of [preparation], for the stream of a page that waits for its texts. */
public fun progress(
    frame: Frame,
    preparation: Preparation,
): ComposeHtml = siteFragment(frame.words()) { Progress(preparation) }

/** Returns the page for an address that is not the address of a page of an act. */
public fun noPage(frame: Frame): ComposeHtml {
    val title = frame.words().text("act.none.title")
    return siteDocument(frame, title) { NoPage("act.none.page") }
}

/** Returns the page for an address whose act the Publications Office does not have. */
public fun noAct(frame: Frame): ComposeHtml {
    val title = frame.words().text("act.none.title")
    return siteDocument(frame, title) { NoPage("act.none.act") }
}

/** Returns the page for an address in a form that the viewer does not use, for example with a day. */
public fun addressGone(frame: Frame): ComposeHtml {
    val title = frame.words().text("act.none.title")
    return siteDocument(frame, title) { NoPage("act.none.gone") }
}

/**
 * Returns the page for an act that the Publications Office did not tell about in time, with a link
 * to [again], the address of the page.
 */
public fun notAnswered(
    frame: Frame,
    again: String,
): ComposeHtml = siteDocument(frame, frame.words().text("act.waiting.title")) { NotAnswered(again) }

/** Writes a page that says that the address has no page, with a link to Find. */
@Composable
internal fun NoPage(key: String) {
    Div({ classes("act-page") }) {
        H1({ classes("title") }) { Say("act.none.title") }
        P { Say(key) }
        P { A(href = "/") { Say("act.find") } }
    }
}

/** Writes a page that says that the Publications Office did not answer yet, with a link to [again]. */
@Composable
internal fun NotAnswered(again: String) {
    Div({ classes("act-page") }) {
        H1({ classes("title") }) { Say("act.waiting.title") }
        P { Say("act.waiting.words") }
        P { A(href = again) { Say("act.text.again") } }
    }
}
