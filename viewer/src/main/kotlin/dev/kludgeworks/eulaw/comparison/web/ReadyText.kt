// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.web

import dev.kludgeworks.eulaw.comparison.ActPage
import dev.kludgeworks.eulaw.comparison.ActText
import dev.kludgeworks.eulaw.legaltext.ImageBinding

/**
 * The text of the page of an act when its texts are ready: the [text] that the read model gives,
 * with the [images] of the later text and the [deletedImages] of the earlier text.
 */
public class ReadyText(
    public val text: ActText<ActPage.Change>,
    public val images: ImageBinding?,
    public val deletedImages: ImageBinding?,
)
