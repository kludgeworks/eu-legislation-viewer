// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location.Found;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.WhereAPlaceIs.APlaceIsTheOccurrencesItNames;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.WhereAPlaceIs.APlaceTheTextDoesNotHave;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.WhereAPlaceIs.Facts;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.plugin.core.PluginRegistry;

/**
 * Asks the rule point {@link WhereAPlaceIs} which occurrences of a text a place is. It finds the
 * facts that the rules read and gives them to the point. It decides nothing about the law.
 */
@Service
public class PlacesOfAText {

  private final PluginRegistry<WhereAPlaceIs, Facts> where;
  private final APlaceIsTheOccurrencesItNames names;
  private final APlaceTheTextDoesNotHave holds;

  PlacesOfAText(
      List<WhereAPlaceIs> where,
      APlaceIsTheOccurrencesItNames names,
      APlaceTheTextDoesNotHave holds) {
    this.where = PluginRegistry.of(where);
    this.names = names;
    this.holds = holds;
  }

  /**
   * Returns the place of {@code change} in a text: the occurrences of the text that its location
   * names. What the change did, the kept deletions of the text and its live provisions tell where
   * the place is a deleted provision that the text keeps, and not the live provision with the same
   * number.
   *
   * @param occurrences the occurrences of the text, made ready one time
   * @param text the tags of the same text
   * @return the place, or empty if the text does not have it
   */
  public Optional<Found> place(Amendment change, TextOccurrences occurrences, TextTags text) {
    return ask(
        names,
        new Facts(
            change.location(),
            change.role(),
            occurrences,
            text.deletedOccurrencesOf(change.act()),
            text::live));
  }

  /**
   * Returns the occurrences of a text that {@code location} is. Returns empty where a code finds no
   * occurrence or several occurrences. It does not know the change or the kept deletions of the
   * text: where the text keeps a deleted provision and has a live provision with the same number,
   * use {@link #place}.
   *
   * @param occurrences the occurrences of the text, made ready one time
   */
  public Optional<Found> in(Location location, TextOccurrences occurrences) {
    return ask(names, of(location, occurrences));
  }

  /**
   * Returns the occurrences of a text that {@code location} is, as {@link #in} does. If the text
   * does not have it, it returns the nearest occurrence that holds it, as within. Returns empty if
   * the text has no occurrence that holds it, or if a code finds several occurrences.
   */
  public Optional<Found> around(Location location, TextOccurrences occurrences) {
    var facts = of(location, occurrences);
    return where.getPluginFor(facts).map(rule -> rule.answer(facts));
  }

  /**
   * Returns the occurrence of a text that holds {@code location}, if the text does not have it.
   * Returns empty if the text has it, or if no occurrence holds it.
   */
  public Optional<Found> holder(Location location, TextOccurrences occurrences) {
    return ask(holds, of(location, occurrences));
  }

  private static Facts of(Location location, TextOccurrences occurrences) {
    return new Facts(location, Amendment.Role.OTHER, occurrences, Set.of(), eId -> false);
  }

  private static Optional<Found> ask(WhereAPlaceIs rule, Facts facts) {
    return rule.supports(facts) ? Optional.of(rule.answer(facts)) : Optional.empty();
  }
}
