// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.ingest;

import dev.kludgeworks.eulaw.language.Language;
import org.jmolecules.event.annotation.DomainEvent;

/**
 * The text of a version in a language is converted and stored. The content module has it, by the
 * CELEX and the language.
 */
@DomainEvent
public record TextConverted(String celex, Language language) {}
