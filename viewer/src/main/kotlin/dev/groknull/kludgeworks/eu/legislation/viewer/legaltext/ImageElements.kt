// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.image.ImageUrls
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Figure
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Link
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Img
import org.jetbrains.compose.web.dom.Span

/** Writes a figure with a preview when available, followed by its children. */
@Composable
internal fun LegalFigure(element: Element) {
    val binding = LocalImageBinding.current
    val preview = imagePreviewUrl(binding, element.attribute("src"))
    Figure({
        classes("figure")
        imageData(element)
    }) {
        if (preview != null) {
            Img(src = preview, alt = "") { previewAttributes(element) }
        }
        LegalChildren(element)
    }
}

/** Writes an inline image preview, or a placeholder when the file is unavailable. */
@Composable
internal fun LegalImage(element: Element) {
    val binding = LocalImageBinding.current
    val preview = imagePreviewUrl(binding, element.attribute("src"))
    if (preview == null) {
        Span({
            classes("img")
            imageData(element)
        }) {}
    } else {
        Img(src = preview, alt = "") {
            classes("img")
            imageData(element)
            previewAttributes(element)
        }
    }
}

/** Writes the source filename and content type when the element supplies them. */
private fun AttrsScope<*>.imageData(element: Element) {
    element.attribute("src")?.let { data("src", it) }
    element.attribute("content")?.let { data("content", it) }
}

/** Writes the alternative-text key and loading hints for a preview. */
private fun AttrsScope<*>.previewAttributes(element: Element) {
    data("says-alt", imageKind(element))
    attr("loading", "lazy")
    attr("decoding", "async")
}

/** Returns the viewer preview address for a file registered to the bound text. */
private fun imagePreviewUrl(
    binding: ImageBinding?,
    src: String?,
): String? {
    if (binding == null || src == null) return null
    val version = binding.version
    val preview =
        when {
            src !in binding.files || src.codePoints().allMatch(Character::isWhitespace) -> null
            version == null -> ImageUrls.preview(binding.text, src)
            else -> ImageUrls.preview(binding.text, src, version)
        }
    return preview?.let { if (Link.withinTheViewerOrOnTheWeb(it)) it else "" }
}

/** Returns the script's alternative-text key for this figure or inline image. */
private fun imageKind(element: Element): String =
    when (element.attribute("content")) {
        "character" -> Words.scriptKey("image.character")
        "form" -> Words.scriptKey("image.form")
        "formula" -> Words.scriptKey("image.formula")
        "signature" -> Words.scriptKey("image.signature")
        "techDesign" -> Words.scriptKey("image.techDesign")
        else -> if (element.name() == "figure") Words.scriptKey("image.figure") else Words.scriptKey("image.image")
    }
