// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The versions before and after the changes of an amending act ({@code TheChangesOfAnAct.texts}).
 */
@ValueObject
public record AmendmentTexts(@Nullable Version earlier, Version later) {

  /** Returns the versions with built texts from the first text through the last possible text. */
  public static List<Version> builtFrom(Versions versions, Version first, Version through) {
    var all = versions.timeline().versions();
    return all.subList(all.indexOf(first), all.indexOf(through) + 1).stream()
        .filter(version -> versions.preparation().texts().get(version) instanceof Text.Ready)
        .toList();
  }

  /** Returns whether the texts from the first text through the last possible text are settled. */
  public static boolean settledFrom(Versions versions, Version first, Version through) {
    var all = versions.timeline().versions();
    return all.subList(all.indexOf(first), all.indexOf(through) + 1).stream()
        .map(version -> versions.preparation().texts().get(version))
        .allMatch(text -> text == null || text.settled());
  }

  /** Returns whether a text from the first text through the last possible text failed. */
  public static boolean failedFrom(Versions versions, Version first, Version through) {
    var all = versions.timeline().versions();
    return all.subList(all.indexOf(first), all.indexOf(through) + 1).stream()
        .anyMatch(version -> versions.preparation().texts().get(version) instanceof Text.Failed);
  }
}
