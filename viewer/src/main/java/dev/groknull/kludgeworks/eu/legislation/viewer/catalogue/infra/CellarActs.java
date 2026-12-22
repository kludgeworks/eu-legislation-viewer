// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ActSource;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.Sparql;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.SparqlResult;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Reads acts from Cellar's RDF, which uses the CDM ontology. For an act, it reads:
 *
 * <ul>
 *   <li>the work, by its CELEX number. If necessary, it finds the CELEX number from the ELI.
 *   <li>the consolidations based on the work.
 *   <li>the languages that each version has its text in.
 *   <li>the dates of the act, and of the acts that its versions integrate, with {@link
 *       CellarDates}.
 *   <li>its titles.
 *   <li>what other acts did to its provisions, with {@link CellarAmendments}.
 *   <li>how the act, the acts its versions integrate and the acts that set a day of its dates were
 *       published, with {@link CellarPublications}.
 * </ul>
 *
 * <p>It uses ten queries, kept next to this class: {@code act.rq}, {@code act-by-eli.rq}, {@code
 * act-by-version.rq}, {@code versions.rq}, {@code languages.rq}, {@code dates.rq}, {@code
 * titles.rq}, {@code amendments.rq}, {@code publications.rq} and {@code publications-of.rq}. All of
 * them except the two that find an act by another identifier, and {@code publications-of.rq}, run
 * at the same time for one act. {@code publications-of.rq} runs after {@code dates.rq}, and only if
 * an act sets a day of a date ({@link CellarDates#settingActs}). {@link CellarActAssembler} makes
 * the act from the answers.
 */
@Component
class CellarActs implements ActSource {
  private static final Logger LOG = LoggerFactory.getLogger(CellarActs.class);
  private static final String ACT_BY_ELI = Sparql.template(CellarActs.class, "act-by-eli.rq");
  private static final String ACT_BY_VERSION =
      Sparql.template(CellarActs.class, "act-by-version.rq");
  private static final String PUBLICATIONS_OF =
      Sparql.template(CellarActs.class, "publications-of.rq");

  private final Sparql sparql;
  private final CellarDates.EnactedDateLookup enactedDates;
  private final CellarActAssembler assembler;
  private final CellarDates cellarDates;

  CellarActs(
      Sparql sparql,
      CellarDates.EnactedDateLookup enactedDates,
      CellarActAssembler assembler,
      CellarDates cellarDates) {
    this.sparql = sparql;
    this.enactedDates = enactedDates;
    this.assembler = assembler;
    this.cellarDates = cellarDates;
  }

  @Override
  public Optional<Act> find(ActIdentifier id) {
    var started = System.nanoTime();
    var values = Map.of("celex", id.celex());
    var work = select(ActQuery.ACT, values);
    var versions = select(ActQuery.VERSIONS, values);
    var languages = select(ActQuery.LANGUAGES, values);
    var dates = select(ActQuery.DATES, values);
    var titles = select(ActQuery.TITLES, values);
    var amendments = select(ActQuery.AMENDMENTS, values);
    var publications = select(ActQuery.PUBLICATIONS, values);
    var setting = dates.thenCompose(this::publicationsOfSettingActs);
    var act =
        assembler.act(
            id,
            Sparql.join(work),
            Sparql.join(versions),
            Sparql.join(languages),
            Sparql.join(dates),
            Sparql.join(titles),
            Sparql.join(amendments),
            Sparql.join(publications),
            Sparql.join(setting),
            enactedDates);
    var took = Duration.ofNanos(System.nanoTime() - started).toMillis();
    act.ifPresentOrElse(
        a ->
            LOG.info(
                "Read {} from Cellar: {} versions, titles in {} languages, {} dates of its own,"
                    + " dates of {} amending acts, {} amended locations, {} publications, in {}"
                    + " ms",
                id,
                a.timeline().versions().size(),
                a.titles().size(),
                a.dates().own().size(),
                a.dates().amending().size(),
                a.amendments().size(),
                a.publications().size(),
                took),
        () -> LOG.info("{} isn't in Cellar ({} ms)", id, took));
    return act;
  }

  @Override
  public Optional<Act> find(Eli eli) {
    var id =
        assembler.identity(
            "the ELI " + eli, sparql.select(Sparql.fill(ACT_BY_ELI, Map.of("eli", eli.path()))));
    LOG.debug("ELI {} is {}", eli, id.map(ActIdentifier::celex).orElse("no act in Cellar"));
    return id.flatMap(this::find);
  }

  private enum ActQuery {
    ACT,
    VERSIONS,
    LANGUAGES,
    DATES,
    TITLES,
    AMENDMENTS,
    PUBLICATIONS;

    final String templateName = name().toLowerCase(Locale.ROOT);
    final String template = Sparql.template(CellarActs.class, templateName + ".rq");
  }

  /**
   * Asks Cellar how the acts that set a day of a date in {@code dates} were published. It asks
   * nothing if no act sets a day.
   */
  private CompletableFuture<SparqlResult> publicationsOfSettingActs(SparqlResult dates) {
    var acts = cellarDates.settingActs(dates).stream().map(ActIdentifier::celex).toList();
    return acts.isEmpty()
        ? CompletableFuture.completedFuture(CellarActAssembler.NONE)
        : sparql.answer(
            Sparql.fillStrings(PUBLICATIONS_OF, Map.of("celexes", acts)), "publications-of");
  }

  /** Fills the query template with {@code values} and sends it to Cellar. */
  private CompletableFuture<SparqlResult> select(ActQuery query, Map<String, String> values) {
    return sparql.answer(Sparql.fill(query.template, values), query.templateName);
  }

  @Override
  public Optional<Act> findByVersion(String celex) {
    var id =
        assembler.identity(
            "the version " + celex,
            sparql.select(Sparql.fill(ACT_BY_VERSION, Map.of("version", celex))));
    LOG.debug(
        "The version {} is of {}", celex, id.map(ActIdentifier::celex).orElse("no act in Cellar"));
    return id.flatMap(this::find);
  }
}
