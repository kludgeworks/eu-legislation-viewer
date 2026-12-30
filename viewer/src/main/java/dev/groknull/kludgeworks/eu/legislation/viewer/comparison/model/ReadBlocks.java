// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Function;

/**
 * What the blocks of one comparison say ({@link Wording#matched}), each read once. A comparison
 * asks for the blocks of a provision again for each occurrence inserted in it. A block is known by
 * its identity: to hash an element by its value reads its whole tree. Make one for each comparison.
 */
final class ReadBlocks {

  private final Function<Element, String> reading;

  // The type says that the keys compare by identity. Error Prone IdentityHashMapUsage asks for it.
  @SuppressWarnings("PMD.LooseCoupling")
  private final IdentityHashMap<Element, String> matched = new IdentityHashMap<>();

  ReadBlocks(Function<Element, String> reading) {
    this.reading = reading;
  }

  /** Returns {@link Wording#matched} of {@code block}. */
  String matched(Element block) {
    return matched.computeIfAbsent(block, reading);
  }

  /** Returns {@link #matched} of each of {@code blocks}. */
  List<String> keys(List<Element> blocks) {
    return blocks.stream().map(this::matched).toList();
  }
}
