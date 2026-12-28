// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.SparqlResult;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;

/**
 * Gives acts as Cellar has them, from its recorded answers. The answers are in {@code
 * viewer/src/test/resources/acts}, and the file {@code SOURCE} there lists them. This class reads
 * them as {@link CellarActs} reads Cellar's live answers, with the answer to {@code
 * publications-of.rq} where an act sets a day of a date.
 */
public final class RecordedActs {
  private RecordedActs() {}

  /** The act {@code id}, from its recorded answers to the queries of {@link CellarActs}. */
  public static Act act(ActIdentifier id) {
    return CellarReading.assembler()
        .act(
            id,
            answer("act-" + id.celex() + ".json"),
            answer("versions-" + id.celex() + ".json"),
            answer("languages-" + id.celex() + ".json"),
            answer("dates-" + id.celex() + ".json"),
            answer("titles-" + id.celex() + ".json"),
            answer("amendments-" + id.celex() + ".json"),
            answer("publications-" + id.celex() + ".json"),
            setting(id),
            RecordedActs::enacted)
        .orElseThrow();
  }

  /** Returns {@code act} with the versions of {@code timeline} in place of its own. */
  public static Act withTimeline(Act act, Timeline timeline) {
    return new Act(
        act.id(),
        act.eli(),
        act.type(),
        act.titles(),
        act.dateOfDocument(),
        act.inForce(),
        act.endOfValidity(),
        act.repealedBy(),
        timeline,
        act.dates(),
        act.amendments(),
        act.publications());
  }

  private static List<EnactedDates.Article> enacted(ActIdentifier act) {
    var resource = "/acts/enacted-" + act.celex() + ".xml";
    try (var in = RecordedActs.class.getResourceAsStream(resource)) {
      return in == null ? List.of() : EnactedDates.parseArticles(act, in);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * The recorded answer to {@code publications-of.rq} for the acts that set a day of the dates of
   * {@code id}, or no rows where no act sets one.
   */
  private static SparqlResult setting(ActIdentifier id) {
    var name = "publications-of-" + id.celex() + ".json";
    return RecordedActs.class.getResource("/acts/" + name) == null
        ? new SparqlResult(List.of(), List.of())
        : answer(name);
  }

  /** The recorded answer {@code name}. */
  public static SparqlResult answer(String name) {
    var resource = "/acts/" + name;
    try (var in =
        Objects.requireNonNull(RecordedActs.class.getResourceAsStream(resource), resource)) {
      return SparqlResult.parse(in.readAllBytes());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
