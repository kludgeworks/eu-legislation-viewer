// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * What the ▼ tags of a text in Read say and where they lead, one entry for each act that amended
 * the act up to the version read. The tags are in the text, which the content module renders
 * without knowing the act; js/tags.js looks each tag's act up here.
 *
 * <p>A tag's hover says what happened, which act did it and when that act applies: "Replaced by
 * 2026/449 · applies from 1 October 2026 · Article 2 of 2026/449". A click opens the history of the
 * provision, {@link ProvisionView}.
 *
 * @param tags one entry for each amending act, in the order the versions include them
 */
public record TagsView(List<Tag> tags) {

  private static final String DAY = "day";

  public TagsView {
    tags = List.copyOf(tags);
  }

  /**
   * Returns the tags of the text of {@code reading}, a version of the act of {@code overTime}, in
   * its language. {@code inTheLanguage} are the versions of the act in that language. {@code plain}
   * gives how the page cites an act by its number alone.
   */
  public static TagsView of(
      ActOverTime overTime,
      Version reading,
      InTheLanguage inTheLanguage,
      Function<ActIdentifier, String> plain) {
    var act = overTime.act();
    var versions =
        inTheLanguage
            .versions()
            .map(Timeline::versions)
            .filter(those -> those.contains(reading))
            .orElseGet(() -> act.timeline().versions());
    var seen = new LinkedHashSet<ActIdentifier>();
    for (var version : versions) {
      if (!version.date().isAfter(reading.date())) {
        seen.addAll(version.integrates());
      }
    }
    return new TagsView(
        seen.stream()
            .map(each ->
                new Tag(each.celex(), applies(overTime, new Cited(each, plain.apply(each)))))
            .toList());
  }

  /**
   * Returns when {@code amending} applies, with the clause that says so, from {@link
   * ActOverTime#applying}. For example, "applies from 1 April 2023 · Article 2 of 2023/566", or
   * "applies from more than one day, first from 22 March 2026 · Article 2 of 2026/449". It is the
   * act's date, not the occurrence's: an act that applies from more than one day says when the
   * first part starts. Returns null if Cellar has no day for it and no clause that sets one.
   */
  static @Nullable Message applies(ActOverTime overTime, Cited amending) {
    return overTime
        .applying(amending.id())
        .map(applying -> {
          var clause = HistoryMessages.clause(applying.dates(), amending.citation());
          return switch (applying) {
            case Applying.From from ->
                cited(Message.of("tag.applies.from").with(DAY, from.day()), clause);
            case Applying.FromMoreThanOneDay parts ->
                cited(Message.of("tag.applies.moreThanOne").with(DAY, parts.first()), clause);
            case Applying.InForce inForce ->
                cited(Message.of("tag.inForce").with(DAY, inForce.day()), clause);
            case Applying.SetBy _ ->
                clause == null ? null : Message.of("tag.applies.setBy").with("clause", clause);
          };
        })
        .orElse(null);
  }

  /** Returns {@code applies} with the clause that sets the date after it, if the data names one. */
  private static Message cited(Message applies, @Nullable Message clause) {
    return clause == null
        ? applies
        : Message.of("tag.withClause").with("applies", applies).with("clause", clause);
  }

  public record Tag(String act, @Nullable Message applies) {}
}
