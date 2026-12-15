// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime.AmendmentStart;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import org.jspecify.annotations.Nullable;

/** The versions before and after the changes of an amending act. */
public record AmendmentTexts(@Nullable Version earlier, Version later) {

  /** Returns the texts from the differences that the act made between successive built texts. */
  public static AmendmentTexts of(
      AmendmentStart start, List<Version> built, BiPredicate<Version, Version> changedByAct) {
    var changes = new ArrayList<Version>();
    for (int i = 1; i < built.size(); i++) {
      if (changedByAct.test(built.get(i - 1), built.get(i))) {
        changes.add(built.get(i));
      }
    }
    var range =
        ActOverTime.twoTextsOfAnAmendingAct(start.versions(), start.including(), changes)
            .orElseThrow();
    return new AmendmentTexts(range.start().earlier(), range.later());
  }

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
}
