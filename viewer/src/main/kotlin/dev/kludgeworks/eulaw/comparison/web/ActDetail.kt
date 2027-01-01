// SPDX-License-Identifier: MIT
@file:JvmName("ActDetails")

package dev.kludgeworks.eulaw.comparison.web

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import dev.kludgeworks.eulaw.catalogue.ActAddress
import dev.kludgeworks.eulaw.catalogue.ActIdentifier
import dev.kludgeworks.eulaw.catalogue.ProvisionId
import dev.kludgeworks.eulaw.comparison.ActPage
import dev.kludgeworks.eulaw.comparison.DifferenceId
import dev.kludgeworks.eulaw.legaltext.ImageBinding
import dev.kludgeworks.eulaw.legaltext.Provision
import dev.kludgeworks.eulaw.site.Frame
import dev.kludgeworks.eulaw.site.Swap
import dev.kludgeworks.eulaw.site.hxGet
import dev.kludgeworks.eulaw.site.hxSwap
import dev.kludgeworks.eulaw.site.hxTarget
import dev.kludgeworks.eulaw.site.siteFragment
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Div
import org.springframework.experimental.compose.servlet.ComposeHtml
import java.net.URLEncoder
import java.nio.charset.StandardCharsets.UTF_8
import java.util.Base64

/** The address of a detail within the text of an act. */
public data class ActDetailAddress(
    val page: ActAddress,
    val difference: DifferenceId?,
    val provision: ProvisionId?,
    val amendment: ActIdentifier?,
) {
    internal val slot: String
        get() {
            val kind = if (difference == null) HISTORY else WORDING
            val path = difference?.path() ?: requireNotNull(provision).path()
            val key = Base64.getUrlEncoder().withoutPadding().encodeToString(path.toByteArray(UTF_8))
            return "$kind-$key"
        }

    internal val opener: String get() = "$slot-link"
    internal val closed: String get() = "${page.href()}#$opener"

    internal fun href(): String {
        val href = page.href()
        return href + parameters(if ('?' in href) "&" else "?", includeDetail = true) + "#$slot"
    }

    internal fun fragment(): String {
        val history = provision
        val path = history?.path() ?: requireNotNull(difference).path()
        val kind = if (history == null) CHANGES else HISTORY
        val encoded = path.split("/").joinToString("/") { encode(it) }
        val with = page.with()?.let { "?${ActAddress.WITH}=${encode(it.celex())}" }.orEmpty()
        return "${page.path()}/$kind/$encoded$with" +
            parameters(if (with.isEmpty()) "?" else "&", includeDetail = false)
    }

    private fun parameters(
        start: String,
        includeDetail: Boolean,
    ): String {
        val parts =
            buildList {
                difference?.takeIf { includeDetail || provision != null }?.let { add("$CHANGE=${encode(it.path())}") }
                if (includeDetail) provision?.let { add("$HISTORY=${encode(it.path())}") }
                amendment?.let { add("$AMENDMENT=${encode(it.celex())}") }
                if (!includeDetail && page.changesHidden()) add("${ActAddress.CHANGES}=${ActAddress.HIDDEN}")
            }
        return if (parts.isEmpty()) "" else parts.joinToString("&", prefix = start)
    }

    public companion object {
        /** The segment before a difference in the path of a fragment. */
        public const val CHANGES: String = "changes"

        /** The parameter with a difference. */
        public const val CHANGE: String = "change"

        /** The segment before a provision in the path of a fragment, and the parameter with one. */
        public const val HISTORY: String = "history"

        /** The parameter with the amending act that a history opens at. */
        public const val AMENDMENT: String = "amendment"

        private const val WORDING = "wording"
    }
}

private fun encode(value: String): String = URLEncoder.encode(value, UTF_8).replace("+", "%20")

/** The detail to render in its slot, either in the page or as a fragment. */
public sealed interface ActDetail {
    public val address: ActDetailAddress

    public data class Wording(
        override val address: ActDetailAddress,
        val opened: ActPage.Wording,
        val history: ProvisionId?,
        val beforeImages: ImageBinding?,
        val afterImages: ImageBinding?,
    ) : ActDetail

    public data class History(
        override val address: ActDetailAddress,
        val history: ActPage.History,
    ) : ActDetail
}

/** Returns the content to swap into the detail slot. */
public fun actDetail(
    frame: Frame,
    detail: ActDetail,
): ComposeHtml = siteFragment(frame.words()) { DetailContent(detail) }

/**
 * The language of the words of the viewer inside the legal text, or null where they have the
 * language of the page already. The legal text has the language of the act, so each element of the
 * viewer inside it says its own language.
 */
internal val LocalViewerLanguage = compositionLocalOf<String?> { null }

/** Marks an element of the viewer, inside the legal text, with the language of the viewer. */
internal fun AttrsScope<*>.viewerLanguage(language: String?) {
    language?.let { attr("lang", it) }
}

@Composable
internal fun DetailSlot(
    address: ActDetailAddress,
    detail: ActDetail?,
    historyMark: Boolean = false,
) {
    val language = LocalViewerLanguage.current
    Div({
        id(address.slot)
        viewerLanguage(language)
        attr("data-act-detail-slot", "")
        if (historyMark) classes("history-at-mark")
    }) {
        if (detail?.address?.slot == address.slot) DetailContent(detail)
    }
}

@Composable
private fun DetailContent(detail: ActDetail) {
    when (detail) {
        is ActDetail.Wording -> OpenChange(detail)
        is ActDetail.History -> ProvisionHistory(detail)
    }
}

internal fun AttrsScope<*>.opens(address: ActDetailAddress) {
    hxGet(address.fragment())
    hxTarget("#${address.slot}")
    hxSwap(Swap.InnerHtml)
}

/** Returns the identity of [provision], which the legal text asks a control for. */
internal fun identity(provision: Provision): ProvisionId =
    when (provision) {
        is Provision.Title -> ProvisionId.Title()
        is Provision.Live -> ProvisionId.Occurrence(provision.eId)
        is Provision.Deleted -> ProvisionId.Deleted(provision.eId)
    }
