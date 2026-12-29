// SPDX-License-Identifier: MIT
@file:JvmName("SiteDocument")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.jetbrains.compose.web.attributes.LinkRel
import org.jetbrains.compose.web.attributes.href
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Body
import org.jetbrains.compose.web.dom.Head
import org.jetbrains.compose.web.dom.Html
import org.jetbrains.compose.web.dom.Link
import org.jetbrains.compose.web.dom.Main
import org.jetbrains.compose.web.dom.Meta
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Title
import org.springframework.experimental.compose.servlet.ComposeHtml
import org.springframework.experimental.compose.servlet.composeHtmlDocument

/** Returns the document of a page with the words of the viewer in the language of [frame]. */
public fun siteDocument(
    frame: Frame,
    title: String,
    search: Boolean = true,
    head: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
): ComposeHtml = siteDocument(frame, SiteTitle(title), { SiteBar(frame, search) }, head, content)

/** Returns the document of a page with its own [bar], and a [title] that can be in the language of the act. */
public fun siteDocument(
    frame: Frame,
    title: SiteTitle,
    bar: @Composable () -> Unit,
    head: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
): ComposeHtml =
    composeHtmlDocument(hydratable = false) {
        CompositionLocalProvider(LocalWords provides frame.words()) {
            Html(attrs = {
                lang(frame.words().language())
                attr("data-theme", frame.theme().code())
            }) {
                SiteHead(frame, title, head)
                Body {
                    SiteNotice()
                    bar()
                    Main { content() }
                }
            }
        }
    }

@Composable
private fun SiteHead(
    frame: Frame,
    title: SiteTitle,
    head: @Composable () -> Unit,
) {
    val assets = frame.assets()
    Head {
        Meta { attr("charset", "utf-8") }
        NamedMeta("viewport", "width=device-width, initial-scale=1")
        NamedMeta("color-scheme", "light dark")
        Title(attrs = { title.language?.let { lang(it) } }) { Text(title.text) }
        frame.words().scripts().forEach { (key, value) -> NamedMeta("words:$key", value) }
        SiteIcons(assets.icons())
        assets.css().forEach { url ->
            Link {
                rel(LinkRel.Stylesheet)
                href(url)
            }
        }
        ImportMap(assets.imports())
        assets.scripts().forEach { script ->
            when (script.kind()) {
                Frame.Assets.Script.Kind.DEFERRED -> DeferredScript(script.src())
                Frame.Assets.Script.Kind.MODULE -> ModuleScript(script.src())
            }
        }
        head()
    }
}

@Composable
private fun NamedMeta(
    name: String,
    content: String,
) {
    Meta {
        attr("name", name)
        attr("content", content)
    }
}

@Composable
private fun SiteIcons(icons: Frame.Assets.Icons) {
    Link {
        rel(LinkRel.Icon)
        href(icons.svg())
        type("image/svg+xml")
    }
    Link {
        rel(LinkRel.Icon)
        href(icons.ico())
        attr("sizes", "32x32")
    }
    Link {
        attr("rel", "apple-touch-icon")
        href(icons.touch())
    }
}
