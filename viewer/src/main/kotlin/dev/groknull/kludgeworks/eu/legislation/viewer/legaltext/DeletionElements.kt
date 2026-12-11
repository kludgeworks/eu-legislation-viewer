// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

/** The deletions that an ordinary text keeps, and its deleted footnotes. Unit L1e writes them. */
internal val deletionElements: List<OwnElement> =
    listOf(
        NotPorted("deleted", "L1e"),
        NotPorted("footnotes/deleted", "L1e"),
    )
