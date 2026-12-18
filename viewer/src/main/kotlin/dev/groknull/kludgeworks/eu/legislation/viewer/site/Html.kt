// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.TagElement

/** Writes a `<template>` element. */
@Composable
public fun Template(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("template", attrs) { content() }

/** Writes a `<noscript>` element. */
@Composable
public fun Noscript(content: @Composable () -> Unit): Unit = TagElement<HTMLElement>("noscript", null) { content() }

@Composable
public fun Details(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("details", attrs) { content() }

@Composable
public fun Summary(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("summary", attrs) { content() }

@Composable
public fun Time(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("time", attrs) { content() }

@Composable
public fun Strong(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("strong", attrs) { content() }

@Composable
public fun U(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("u", attrs) { content() }

@Composable
public fun Progress(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("progress", attrs) { content() }

/** Writes an `<ins>` element: words that a text inserted. */
@Composable
public fun Ins(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("ins", attrs) { content() }

/** Writes a `<del>` element: words that a text deleted. */
@Composable
public fun Del(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("del", attrs) { content() }
