// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The two versions of a comparison in a language.
 *
 * @param timeline the versions of the act in the language
 * @param from the version of the earlier day
 * @param to the version of the later day
 * @param included what the versions include
 * @param one the act that the comparison is limited to, or null
 * @param start the text before {@code one} and the first text that includes it, or null. It is set
 *     if {@code one} is set.
 */
@ValueObject
public record VersionsCompared(
    Timeline timeline,
    Version from,
    Version to,
    Inclusions included,
    @Nullable ActIdentifier one,
    ActOverTime.@Nullable AmendmentStart start) {

  public VersionsCompared {
    if ((one == null) != (start == null)) {
      throw new IllegalArgumentException("Give both the act and its first text, or neither");
    }
  }
}
