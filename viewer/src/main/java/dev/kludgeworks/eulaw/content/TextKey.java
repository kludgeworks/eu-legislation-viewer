// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

/** The name of an attribute whose value is free text, a number or an identifier. */
public sealed interface TextKey extends AttributeKey
    permits AttributeName, MarkAttribute, ForeignAttribute {}
