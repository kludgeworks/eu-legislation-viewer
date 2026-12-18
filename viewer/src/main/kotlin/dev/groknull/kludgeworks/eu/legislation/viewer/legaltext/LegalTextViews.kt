// SPDX-License-Identifier: MIT
@file:JvmName("LegalTextViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

/** Returns whether [name] has a writer outside a specific parent. */
public fun renders(name: String): Boolean = how(null, name) != null

/** Image bindings for the [current] and [deleted] sides of the render. */
public class ImageBindings(
    public val current: ImageBinding?,
    public val deleted: ImageBinding?,
)
