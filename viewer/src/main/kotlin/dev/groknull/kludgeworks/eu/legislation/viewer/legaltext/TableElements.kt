// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

/** The tables: a table, its cells and its row groups. Unit L1c writes them. */
internal val tableElements: List<OwnElement> =
    listOf(
        NotPorted("table", "L1c"),
        NotPorted("td", "L1c"),
        NotPorted("rowGroup", "L1c"),
        NotPorted("rowGroup/num", "L1c"),
    )
