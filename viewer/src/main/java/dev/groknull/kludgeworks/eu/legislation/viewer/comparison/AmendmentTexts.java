// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime.AmendmentStart;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import org.jspecify.annotations.Nullable;

/** The versions before and after the changes of an amending act. */
public record AmendmentTexts(@Nullable Version earlier, Version later) {

  /** Gathers the built texts with a difference that the act made, and asks for the later text. */
  public static AmendmentTexts of(
      AmendmentStart start, List<Version> built, BiPredicate<Version, Version> changedByAct) {
    var changes = new ArrayList<Version>();
    for (int i = 1; i < built.size(); i++) {
      if (changedByAct.test(built.get(i - 1), built.get(i))) {
        changes.add(built.get(i));
      }
    }
    return new AmendmentTexts(start.earlier(), laterTextOfAnAmendingAct(start.first(), changes));
  }

  /**
   * The later text of an amending act is the last text with a difference that the act made since
   * the text before. If no such text follows the first text, the first text is the later text.
   *
   * @param first the first text of the amending act
   * @param withChanges the texts after the first text with a difference that the act made since the
   *     text before, in date order
   */
  @BusinessRule(
      group = RuleGroup.THE_CHANGES_OF_ONE_ACT,
      name = "the-later-text-of-an-amending-act")
  public static Version laterTextOfAnAmendingAct(Version first, List<Version> withChanges) {
    return withChanges.isEmpty() ? first : withChanges.getLast();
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

  /** Returns whether a text from the first text through the last possible text failed. */
  public static boolean failedFrom(Versions versions, Version first, Version through) {
    var all = versions.timeline().versions();
    return all.subList(all.indexOf(first), all.indexOf(through) + 1).stream()
        .anyMatch(version -> versions.preparation().texts().get(version) instanceof Text.Failed);
  }
}
