// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

/** What the legal text asks for the control of its history: the title of the act, or an occurrence. */
public sealed interface Provision {
    /** The title of the act. */
    public data object Title : Provision

    /** An occurrence of the text. */
    public data class Live(
        val eId: String,
    ) : Provision

    /** An occurrence that an act deleted, and that the text keeps. */
    public data class Deleted(
        val eId: String,
    ) : Provision
}
