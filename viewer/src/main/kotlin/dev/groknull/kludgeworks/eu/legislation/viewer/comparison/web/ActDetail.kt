// SPDX-License-Identifier: MIT
@file:JvmName("ActDetails")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBinding
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxGet
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSwap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTarget
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteFragment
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
            val kind = if (difference == null) "history" else "wording"
            val path = difference?.path() ?: requireNotNull(provision).path()
            val key = Base64.getUrlEncoder().withoutPadding().encodeToString(path.toByteArray(UTF_8))
            return "$kind-$key"
        }

    internal val opener: String get() = "$slot-link"
    internal val closed: String get() = "${page.href()}#$opener"

    internal fun href(): String {
        val start = if (page.with() == null) "?" else "&"
        return page.href() + parameters(start, includeDetail = true) + "#$slot"
    }

    internal fun fragment(): String {
        val history = provision
        val path = history?.path() ?: requireNotNull(difference).path()
        val kind = if (history == null) "changes" else "history"
        val encoded = path.split("/").joinToString("/") { encode(it) }
        val with = page.with()?.let { "?with=${encode(it.celex())}" }.orEmpty()
        return "${page.path()}/$kind/$encoded$with" +
            parameters(if (with.isEmpty()) "?" else "&", includeDetail = false)
    }

    private fun parameters(
        start: String,
        includeDetail: Boolean,
    ): String {
        val parts =
            buildList {
                difference?.takeIf { includeDetail || provision != null }?.let { add("change=${encode(it.path())}") }
                if (includeDetail) provision?.let { add("history=${encode(it.path())}") }
                amendment?.let { add("amendment=${encode(it.celex())}") }
            }
        return if (parts.isEmpty()) "" else parts.joinToString("&", prefix = start)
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

@Composable
internal fun DetailSlot(
    address: ActDetailAddress,
    detail: ActDetail?,
    historyMark: Boolean = false,
) {
    Div({
        id(address.slot)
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
