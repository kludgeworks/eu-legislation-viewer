// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

/** Lists the values that the swap helpers write to `hx-swap`. */
public enum class Swap(
    /** The value written to `hx-swap`. */
    public val value: String,
) {
    /** Writes `innerHTML` as the swap mode. */
    InnerHtml("innerHTML"),

    /** Writes `outerHTML` as the swap mode. */
    OuterHtml("outerHTML"),

    /** Writes `outerMorph` as the swap mode. */
    OuterMorph("outerMorph"),
}
