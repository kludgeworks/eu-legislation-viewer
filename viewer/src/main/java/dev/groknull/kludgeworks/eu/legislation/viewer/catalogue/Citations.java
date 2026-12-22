// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.plugin.core.PluginRegistry;

/**
 * Asks the rules about a citation that the reader typed: which year each of its numbers can be
 * ({@link AYearOfTwoDigits}), and which acts it names ({@link ACitationGoesToOneAct}).
 */
@Service
public class Citations {

  private final PluginRegistry<AYearOfTwoDigits, String> years;
  private final ACitationGoesToOneAct goesToOneAct;

  Citations(List<AYearOfTwoDigits> years, ACitationGoesToOneAct goesToOneAct) {
    this.years = PluginRegistry.of(years);
    this.goesToOneAct = goesToOneAct;
  }

  /**
   * Returns the year that a number of a citation can be.
   *
   * @param typed the number, as the reader typed it
   * @return the year. Empty if the number can be no year.
   */
  public OptionalInt year(String typed) {
    return years.getRequiredPluginFor(typed).answer(typed);
  }

  /**
   * Returns the years and numbers that the acts of {@code citation} can have: its first number as
   * the year, then its second number as the year. A number that can be no year gives no pair.
   */
  public List<YearAndNumber> yearsAndNumbers(Citation citation) {
    var pairs = new ArrayList<YearAndNumber>();
    year(citation.first())
        .ifPresent(year -> pairs.add(new YearAndNumber(year, Integer.parseInt(citation.second()))));
    year(citation.second())
        .ifPresent(year -> pairs.add(new YearAndNumber(year, Integer.parseInt(citation.first()))));
    return List.copyOf(pairs);
  }

  /**
   * Returns the acts that {@code citation} names, in order. The search goes to the first act.
   *
   * @param citation the citation that the reader typed
   * @param candidates the acts whose year and number are the two numbers of the citation
   */
  public List<ActIdentifier> named(Citation citation, List<Citation.Candidate> candidates) {
    return goesToOneAct.answer(new ACitationGoesToOneAct.Facts(citation, candidates));
  }

  /** A year and a natural number that an act can have. */
  public record YearAndNumber(int year, int number) {}
}
