// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Del
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Div

internal val diffElements: List<OwnElement> = listOf(Ported("diff/del") { DiffDeletion(it) })

private val LocalChangeSign = staticCompositionLocalOf<(@Composable (Int) -> Unit)?> { null }
internal val LocalHistoryTag = staticCompositionLocalOf<((String) -> (@Composable () -> Unit)?)?> { null }
internal val LocalOmitSourceIds = staticCompositionLocalOf { false }

/** Writes the later text with edits in position and the sign of each numbered change. */
@Composable
public fun LegalTextWithChanges(
    element: Element,
    images: ImageBinding? = LocalImageBinding.current,
    deletedImages: ImageBinding? = LocalDeletedImageBinding.current,
    historyTag: ((String) -> (@Composable () -> Unit)?)? = null,
    changeSign: @Composable (Int) -> Unit,
) {
    CompositionLocalProvider(
        LocalImageBinding provides images,
        LocalDeletedImageBinding provides deletedImages,
        LocalChangeSign provides changeSign,
        LocalHistoryTag provides historyTag,
    ) {
        LegalText(element)
    }
}

/** Writes the wording of one side of a change within the legal text. */
@Composable
public fun LegalExcerpt(
    element: Element,
    images: ImageBinding?,
) {
    CompositionLocalProvider(
        LocalOmitSourceIds provides true,
        LocalImageBinding provides images,
    ) {
        LegalText(element)
    }
}

/** Earlier content and copied footnotes leave the live provision anchors available. */
@Composable
internal fun EarlierContent(
    element: Element,
    content: @Composable () -> Unit,
) {
    val active = LocalChangeSign.current != null
    val earlier = active && element.attribute("diff:earlier") != null
    val copiedNotes = active && element.attribute("diff:notes") != null
    when {
        earlier -> {
            CompositionLocalProvider(
                LocalOmitSourceIds provides true,
                LocalImageBinding provides LocalDeletedImageBinding.current,
                content = content,
            )
        }

        copiedNotes -> {
            CompositionLocalProvider(
                LocalOmitSourceIds provides true,
                content = content,
            )
        }

        else -> {
            content()
        }
    }
}

/**
 * Adds the classes of a change to an occurrence: `change` and `change-<kind>` if it is a numbered
 * change, and `removed` if only the earlier text has it, for example a provision deleted inside a
 * changed one.
 */
internal fun AttrsScope<*>.changeAttributes(element: Element) {
    element.attribute("changeKind")?.let { classes("change", "change-$it") }
    if (element.attribute("diff:earlier") != null) classes("removed")
}

@Composable
internal fun occurrenceId(element: Element): String? {
    val eId = element.attribute("eId")
    return if (LocalOmitSourceIds.current) null else eId
}

/** Writes a separate anchor so a live occurrence also keeps its own eId as a link target. */
@Composable
internal fun ChangeSign(element: Element) {
    val number = element.attribute("change")?.toInt()
    val sign = LocalChangeSign.current
    if (number != null && sign != null) {
        Div({
            id("change-$number")
            classes("change-sign")
        }) {
            sign(number)
        }
    }
}

/**
 * Writes the words that a comparison found deleted, where they stood: text, a formula or an image.
 * The images in it are those of the deleted side's text.
 */
@Composable
internal fun DiffDeletion(element: Element) {
    Del({ classes("diff") }) {
        CompositionLocalProvider(LocalImageBinding provides LocalDeletedImageBinding.current) {
            LegalChildren(element)
        }
    }
}
