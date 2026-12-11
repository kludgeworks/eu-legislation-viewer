// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import org.jetbrains.compose.web.attributes.LinkRel
import org.jetbrains.compose.web.attributes.ScriptType
import org.jetbrains.compose.web.attributes.href
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.attributes.src
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Body
import org.jetbrains.compose.web.dom.Head
import org.jetbrains.compose.web.dom.Html
import org.jetbrains.compose.web.dom.InlineScript
import org.jetbrains.compose.web.dom.Link
import org.jetbrains.compose.web.dom.Main
import org.jetbrains.compose.web.dom.Meta
import org.jetbrains.compose.web.dom.Script
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Title

/** Writes the document of a page of the viewer. */
@Composable
public fun SiteDocument(
    frame: Frame,
    title: String,
    head: @Composable () -> Unit = {},
    bar: @Composable () -> Unit = { SiteBar(frame) },
    content: @Composable () -> Unit,
) {
    val words = LocalWords.current
    Html(
        attrs = {
            lang(words.language())
            data("theme", frame.theme().code())
        },
    ) {
        SiteHead(title, words.scripts(), frame.assets(), head)
        Body {
            SiteNotice()
            bar()
            Main { content() }
        }
    }
}

@Composable
private fun SiteHead(
    title: String,
    scriptWords: Map<String, String>,
    assets: Frame.Assets,
    head: @Composable () -> Unit,
) {
    Head {
        Meta { attr("charset", "utf-8") }
        NamedMeta("viewport", "width=device-width, initial-scale=1")
        NamedMeta("color-scheme", "light dark")
        Title { Text(title) }

        scriptWords.forEach { (key, value) -> NamedMeta("words:$key", value) }
        SiteIcons(assets.icons())
        assets.css().forEach { url ->
            Link {
                rel(LinkRel.Stylesheet)
                href(url)
            }
        }
        SiteScripts(assets)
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

@Composable
private fun SiteScripts(assets: Frame.Assets) {
    Script(InlineScript(assets.imports())) { type(ScriptType.ImportMap) }
    DeferredScript(assets.htmx())
    DeferredScript(assets.sse())
    ModuleScript(assets.theme())
    ModuleScript(assets.clock())
    ModuleScript(assets.outline())
    ModuleScript(assets.words())
    ModuleScript(assets.tags())
    ModuleScript(assets.divergenceNotes())
    ModuleScript(assets.sidenotes())
    ModuleScript(assets.copy())
    ModuleScript(assets.daypicker())
    ModuleScript(assets.loading())
}

@Composable
private fun DeferredScript(url: String) {
    Script {
        src(url)
        attr("defer", "")
    }
}

@Composable
private fun ModuleScript(url: String) {
    Script {
        type(ScriptType.Module)
        src(url)
    }
}
