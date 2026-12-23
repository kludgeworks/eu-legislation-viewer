// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Gives the end of validity of an act: the earliest of Cellar's ends. The codes {@code
 * FIN/VAL/PART} ("Partial end of validity") and {@code REMPLPART} ("Partial replacement") of the
 * authority table {@code fd_330} in Cellar's comment mark an end for a part. An end for a part is
 * not the end of an act that Cellar says is in force.
 */
@Kludgement(group = RuleGroup.WHEN_AN_ACT_APPLIES, name = "an-end-for-a-part")
final class AnEndForAPart implements Rule<AnEndForAPart.Facts, Optional<LocalDate>> {

  /** A code of an end for a part as Cellar writes it in its comment. */
  private static final Pattern PARTIAL = Pattern.compile("\\{(?:FIN/VAL/PART|REMPLPART)\\|");

  /**
   * One end of validity.
   *
   * @param day the day. It is not Cellar's 9999-12-31 for an act that is open-ended.
   * @param comment Cellar's comment on the day, or an empty string
   */
  record End(LocalDate day, String comment) {}

  /**
   * The facts that the rule reads.
   *
   * @param inForce whether Cellar says that the act is in force
   * @param ends the ends of validity of the act
   */
  record Facts(boolean inForce, List<End> ends) {}

  @Override
  public Optional<LocalDate> answer(Facts facts) {
    return facts.ends().stream()
        .filter(end -> !facts.inForce() || !PARTIAL.matcher(end.comment()).find())
        .map(End::day)
        .min(Comparator.naturalOrder());
  }
}
