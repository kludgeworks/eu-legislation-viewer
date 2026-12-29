// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.image.ImageUrls
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Img
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.TagElement

/** The figure and inline image writers. */
internal val imageElements: List<OwnElement> =
    listOf(
        OwnElement("figure") { LegalFigure(it) },
        OwnElement("img") { LegalImage(it) },
    )

@Composable
private fun LegalFigure(element: Element) {
    val preview = imagePreviewUrl(LocalImageBinding.current, element.attribute("src"))
    TagElement<HTMLElement>("figure", {
        classes("figure")
        imageData(element)
    }) {
        if (preview != null) {
            Img(src = preview, alt = "") { previewAttributes(element) }
        }
        LegalChildren(element)
    }
}

@Composable
private fun LegalImage(element: Element) {
    val preview = imagePreviewUrl(LocalImageBinding.current, element.attribute("src"))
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

private fun AttrsScope<*>.imageData(element: Element) {
    element.attribute("src")?.let { attr("data-src", it) }
    element.attribute("content")?.let { attr("data-content", it) }
}

private fun AttrsScope<*>.previewAttributes(element: Element) {
    attr("data-says-alt", imageKind(element))
    attr("loading", "lazy")
    attr("decoding", "async")
}

private fun imagePreviewUrl(
    binding: ImageBinding?,
    src: String?,
): String? {
    if (binding == null || src == null) {
        return null
    }
    val version = binding.version
    val preview =
        when {
            src !in binding.files || src.codePoints().allMatch(Character::isWhitespace) -> null
            version == null -> ImageUrls.preview(binding.text, src)
            else -> ImageUrls.preview(binding.text, src, version)
        }
    return preview?.let(::legalAddress)?.ifEmpty { null }
}

private fun imageKind(element: Element): String =
    when (element.attribute("content")) {
        "character" -> "image.character"
        "form" -> "image.form"
        "formula" -> "image.formula"
        "signature" -> "image.signature"
        "techDesign" -> "image.techDesign"
        else -> if (element.name() == "figure") "image.figure" else "image.image"
    }
