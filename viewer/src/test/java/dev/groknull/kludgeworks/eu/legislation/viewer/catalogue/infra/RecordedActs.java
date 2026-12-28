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
 * viewer/src/test/resources/acts}, and the {@code SOURCE} file there lists them. The acts are
 * 2015/1998 (32015R1998), 185/2010 (32010R0185), Directive 76/207 (31976L0207), 917/2004
 * (32004R0917), Directive 2013/36 (32013L0036), 767/2008 (32008R0767), 2018/1862 (32018R1862),
 * 2016/679 (32016R0679), 2020/1812 (32020R1812), 2018/2019 (32018R2019), 881/2004 (32004R0881),
 * 2020/466 (32020R0466), 2023/2713 (32023R2713), 295/2008 (32008R0295), 1073/2013 (32013R1073),
 * Decision 2012/827 (32012D0827), 2020/910 (32020R0910), 692/2008 (32008R0692), 752/93
 * (31993R0752), 920/2005 (32005R0920), 331/2005 (32005R0331), 318/2007 (32007R0318), Directive
 * 2002/53 (32002L0053), 958/2006 (32006R0958), 20/2010 (32010R0020), Decision 2015/435
 * (32015D0435), 2017/894 (32017R0894), Decision 2020/348 (32020D0348), Directive 73/358
 * (31973L0358), 6/2002 (32002R0006), the work 31968R5759 and the agreements 22026A00184,
 * 22021A0430(01), 22002A1230(01), 22014A0611(01), 21999A1204(02) and 22005A0210(01). This class
 * reads them as {@link CellarActs} reads Cellar's live answers, with the answer to {@code
 * publications-of.rq} where an act sets a day of a date (2018/1862, 767/2008, 6/2002 and the
 * agreements).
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
