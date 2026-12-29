// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActText
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBinding

/**
 * The text of the page of an act when its texts are ready: the [text] that the read model gives,
 * with the [images] of the later text and the [deletedImages] of the earlier text.
 */
public class ReadyText(
    public val text: ActText<ActPage.Change>,
    public val images: ImageBinding?,
    public val deletedImages: ImageBinding?,
)
