// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.AttributeNames.CONTENT
import dev.kludgeworks.eulaw.content.AttributeNames.SRC
import dev.kludgeworks.eulaw.content.AttributeValues.ImageContent
import dev.kludgeworks.eulaw.content.Element
import dev.kludgeworks.eulaw.content.ElementNames.FIGURE
import dev.kludgeworks.eulaw.content.ElementNames.IMG
import dev.kludgeworks.eulaw.image.ImageUrls
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Img
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.TagElement

/** The figure and inline image writers. */
internal val imageElements: List<OwnElement> =
    listOf(
        OwnElement(FIGURE) { LegalFigure(it) },
        OwnElement(IMG) { LegalImage(it) },
    )

@Composable
private fun LegalFigure(element: Element) {
    val preview = imagePreviewUrl(LocalImageBinding.current, element.attribute(SRC))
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
    val preview = imagePreviewUrl(LocalImageBinding.current, element.attribute(SRC))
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
    element.attribute(SRC)?.let { attr("data-src", it) }
    element.attribute(CONTENT)?.let { attr("data-content", it) }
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
    when (element.attribute(CONTENT)) {
        ImageContent.CHARACTER -> "image.character"
        ImageContent.FORM -> "image.form"
        ImageContent.FORMULA -> "image.formula"
        ImageContent.SIGNATURE -> "image.signature"
        ImageContent.TECH_DESIGN -> "image.techDesign"
        else -> if (element.name() == FIGURE) "image.figure" else "image.image"
    }
