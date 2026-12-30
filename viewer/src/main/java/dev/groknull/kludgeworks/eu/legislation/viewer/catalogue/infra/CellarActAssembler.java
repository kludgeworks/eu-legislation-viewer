// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.CellarException;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.SparqlResult;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Makes an act from Cellar's answers to the queries of {@link CellarActs}. It reads the dates with
 * {@link CellarDates}, the amendments with {@link CellarAmendments} and the publications with
 * {@link CellarPublications}. It asks Cellar nothing.
 */
@Component
class CellarActAssembler {
  private static final Logger LOG = LoggerFactory.getLogger(CellarActAssembler.class);

  /** An answer with no rows, for a query that need not run. */
  static final SparqlResult NONE = new SparqlResult(List.of(), List.of());

  /** The date Cellar uses when it does not know a date. It occurs as an entry into force. */
  private static final LocalDate UNKNOWN = LocalDate.of(1001, 1, 1);

  /** Cellar's end of validity for an act that is open-ended. */
  private static final LocalDate OPEN = LocalDate.of(9999, 12, 31);

  /**
   * The resource type of an EU treaty. The viewer has no treaty: Cellar has no amendment of a
   * treaty as a whole, no place and no day for a change, and no file that says which file of an
   * edition is the text.
   */
  private static final ResourceType TREATY = new ResourceType("TREATY");

  private static final Pattern WHITESPACE = Pattern.compile("\\s+");

  private final CellarDates cellarDates;
  private final CellarAmendments cellarAmendments;
  private final TheVersions theVersions;

  CellarActAssembler(
      CellarDates cellarDates, CellarAmendments cellarAmendments, TheVersions theVersions) {
    this.cellarDates = cellarDates;
    this.cellarAmendments = cellarAmendments;
    this.theVersions = theVersions;
  }

  /**
   * Reads the act from the answer to {@code act-by-eli.rq} or {@code act-by-version.rq}. It returns
   * none if no work has the identifier. {@code named} says what was asked, for example "the ELI
   * reg_impl/2015/1998".
   *
   * @throws CellarException if the answer does not give one act, for example because several acts
   *     have the identifier
   */
  Optional<ActIdentifier> identity(String named, SparqlResult works) {
    try {
      return theOnly(works);
    } catch (IllegalArgumentException e) {
      throw new CellarException("Cellar's data for " + named + ": " + e.getMessage(), e);
    }
  }

  private static Optional<ActIdentifier> theOnly(SparqlResult works) {
    var celexes = new TreeSet<String>();
    for (var row : works.rows()) {
      celexes.add(row.get("celex"));
    }
    if (celexes.size() > 1) {
      throw new IllegalArgumentException("several acts have it: " + celexes);
    }
    return celexes.stream().findFirst().map(ActIdentifier::new);
  }

  /**
   * Reads the act from the answers to {@code act.rq}, {@code versions.rq}, {@code languages.rq},
   * {@code dates.rq}, {@code titles.rq}, {@code amendments.rq} and {@code publications.rq}, where
   * no act sets a day of a date. It returns none if {@code act.rq} found no work, or the work of a
   * treaty.
   *
   * @throws CellarException if the answers do not make an act. For example, a value is missing,
   *     repeated or of the wrong kind, or the timeline refuses the versions.
   */
  Optional<Act> act(
      ActIdentifier id,
      SparqlResult work,
      SparqlResult consolidations,
      SparqlResult languages,
      SparqlResult dates,
      SparqlResult titles,
      SparqlResult amendments,
      SparqlResult publications,
      CellarDates.EnactedDateLookup enacted) {
    return act(
        id,
        work,
        consolidations,
        languages,
        dates,
        titles,
        amendments,
        publications,
        NONE,
        enacted);
  }

  /**
   * Reads the act from the answers to {@code act.rq}, {@code versions.rq}, {@code languages.rq},
   * {@code dates.rq}, {@code titles.rq}, {@code amendments.rq}, {@code publications.rq} and {@code
   * publications-of.rq} ({@code setting}). It returns none if {@code act.rq} found no work, or the
   * work of a treaty.
   *
   * @throws CellarException if the answers do not make an act. For example, a value is missing,
   *     repeated or of the wrong kind, or the timeline refuses the versions.
   */
  // One parameter for the answer of Cellar to each query.
  @SuppressWarnings("PMD.ExcessiveParameterList")
  Optional<Act> act(
      ActIdentifier id,
      SparqlResult work,
      SparqlResult consolidations,
      SparqlResult languages,
      SparqlResult dates,
      SparqlResult titles,
      SparqlResult amendments,
      SparqlResult publications,
      SparqlResult setting,
      CellarDates.EnactedDateLookup enacted) {
    if (work.rows().isEmpty() || isTreaty(work)) {
      return Optional.empty();
    }
    try {
      return Optional.of(
          read(
              id,
              work,
              titles(titles),
              new Consolidated(consolidations, formexByVersion(languages)),
              cellarDates.byAct(id, dates),
              cellarAmendments.of(id, amendments),
              publications(publications, setting),
              enacted));
    } catch (IllegalArgumentException | DateTimeException e) {
      throw new CellarException("Cellar's data for " + id + ": " + e.getMessage(), e);
    }
  }

  private static boolean isTreaty(SparqlResult work) {
    return distinct(work, "type").stream().map(ResourceType::ofUri).anyMatch(TREATY::equals);
  }

  /** Returns the publications in the answers to {@code publications.rq} and {@code setting}. */
  private static Map<ActIdentifier, Publication> publications(
      SparqlResult publications, SparqlResult setting) {
    var all = new HashMap<>(CellarPublications.byAct(publications));
    CellarPublications.byAct(setting).forEach(all::putIfAbsent);
    return all;
  }

  /** The answer to {@code versions.rq}, and the Formex of each version in each language. */
  private record Consolidated(
      SparqlResult versions, Map<String, Map<Language, Version.Formex>> formex) {}

  /**
   * Reads the act. It throws an {@code IllegalArgumentException} or a {@code DateTimeException} if
   * Cellar's data is wrong.
   */
  private Act read(
      ActIdentifier id,
      SparqlResult work,
      Map<Language, String> titles,
      Consolidated consolidated,
      Map<ActIdentifier, List<ActDate>> rawDates,
      List<Amendment> rawAmendments,
      Map<ActIdentifier, Publication> publications,
      CellarDates.EnactedDateLookup enacted) {
    var checked = cellarDates.checkAgainstPublication(rawDates, publications, enacted);
    var dates = checked.dates();
    var amendments = reconcileAmendments(rawAmendments, checked.corrections());
    var row = work.rows().getFirst();
    var types = distinct(work, "type");
    if (types.size() != 1) {
      throw new IllegalArgumentException("resource types " + types);
    }
    var elis = distinct(work, "eli");
    if (elis.size() > 1) {
      throw new IllegalArgumentException("several ELIs: " + elis);
    }
    var listedEntryIntoForce =
        dates(work, "entryIntoForce").stream().filter(d -> !d.equals(UNKNOWN)).toList();
    var inForce = row.find("inForce").filter(CellarActAssembler::isTrue).isPresent();
    var endOfValidity = new AnEndForAPart(inForce, ends(work)).answer();
    var dateOfDocument = row.find("dateOfDocument").map(cellarDates::day).orElse(null);
    var type = ResourceType.ofUri(types.getFirst());
    var timeline =
        timeline(
            id,
            dates.getOrDefault(id, List.of()),
            listedEntryIntoForce,
            dateOfDocument,
            consolidated.versions(),
            consolidated.formex());
    // The acts that the versions integrate, and the acts that amend the act. An act that amends it
    // can be in no version yet.
    var amending = new HashSet<ActIdentifier>();
    timeline.versions().forEach(v -> amending.addAll(v.integrates()));
    amendments.forEach(amendment -> amending.add(amendment.act()));
    var amendingDates = new HashMap<>(dates);
    amendingDates.keySet().retainAll(amending);
    var published = new HashMap<>(publications);
    // Keep the publications of those acts, and of the acts that set a day of their dates or of the
    // act's own dates, for their citations. Also keep the publication of the act itself, for the
    // act as published.
    var kept = new HashSet<>(amending);
    amendingDates
        .values()
        .forEach(each -> each.forEach(date -> kept.addAll(date.clause().setBy())));
    dates.getOrDefault(id, List.of()).forEach(date -> kept.addAll(date.clause().setBy()));
    published.keySet().retainAll(kept);
    var own = publications.get(id);
    if (own != null) {
      published.put(id, own);
    }
    return new Act(
        id,
        elis.isEmpty() ? null : eli(id, elis.getFirst()),
        type,
        titles,
        dateOfDocument,
        inForce,
        endOfValidity.orElse(null),
        distinct(work, "repealedBy").stream().map(ActIdentifier::new).toList(),
        timeline,
        new ActDates(id, dates.getOrDefault(id, List.of()), amendingDates),
        amendments,
        published);
  }

  /**
   * Moves the day of each amendment to the day that {@code corrections} gives for the act and the
   * day ({@link CellarDates.CheckedDates#corrections}).
   */
  private static List<Amendment> reconcileAmendments(
      List<Amendment> rawAmendments, Map<ActIdentifier, Map<LocalDate, LocalDate>> corrections) {
    return rawAmendments.stream()
        .map(amendment -> {
          var from = amendment.from();
          var corrected =
              from == null ? null : corrections.getOrDefault(amendment.act(), Map.of()).get(from);
          return corrected == null ? amendment : amendment.withFrom(corrected);
        })
        .toList();
  }

  /**
   * Returns the ELI of the act. If the URI is not below {@code http://data.europa.eu/eli/}, it logs
   * a warning and returns none. The viewer still reads the act, by its CELEX number.
   */
  private static @Nullable Eli eli(ActIdentifier id, String uri) {
    var eli = Eli.parse(uri);
    if (eli.isEmpty()) {
      LOG.warn("{}'s ELI isn't one, so it is read without it: {}", id, uri);
    }
    return eli.orElse(null);
  }

  /**
   * Returns the timeline: the consolidated versions that Cellar lists, and the original text where
   * the act has one ({@link TheVersions#originalText}). Each version gets the Formex that {@code
   * formex} has for its CELEX number. A version with no entry in {@code formex} gets none.
   */
  Timeline timeline(
      ActIdentifier id,
      List<ActDate> own,
      List<LocalDate> listedEntryIntoForce,
      @Nullable LocalDate dateOfDocument,
      SparqlResult consolidations,
      Map<String, Map<Language, Version.Formex>> formex) {
    var byVersion = new LinkedHashMap<String, List<SparqlResult.Row>>();
    for (var row : consolidations.rows()) {
      byVersion.computeIfAbsent(row.get("version"), v -> new ArrayList<>()).add(row);
    }
    var versions = new ArrayList<Version>();
    for (var rows : byVersion.values()) {
      var first = rows.getFirst();
      var integrates = new TreeSet<String>();
      for (var row : rows) {
        row.find("listed")
            .filter(ActIdentifier::isCelex)
            .filter(c -> !c.equals(id.celex()))
            .ifPresent(integrates::add);
      }
      var texts = formex.getOrDefault(first.get("version"), Map.of());
      versions.add(
          new Version(
              Version.Kind.CONSOLIDATED,
              LocalDate.parse(first.get("date")),
              first.get("version"),
              !isTrue(first.get("pdf")),
              integrates.stream().map(ActIdentifier::new).toList(),
              texts.keySet(),
              texts));
    }
    versions.sort(Comparator.comparing(Version::date));
    theVersions
        .originalText(
            id,
            own,
            listedEntryIntoForce,
            dateOfDocument,
            versions,
            formex.getOrDefault(id.celex(), Map.of()))
        .ifPresent(versions::add);
    return new Timeline(versions);
  }

  /**
   * Reads the answer to {@code languages.rq} as the Formex of each version in each language, by
   * CELEX number. The CELEX number is the key that {@code versions.rq} gives a version, {@code
   * Version.celex}, so the two answers join on it. It keeps official languages only. Cellar also
   * has expressions in other languages, for example Norwegian for the EEA.
   */
  Map<String, Map<Language, Version.Formex>> formexByVersion(SparqlResult answer) {
    var formex = new HashMap<String, Map<Language, Version.Formex>>();
    for (var row : answer.rows()) {
      var code = row.get("language");
      var language =
          Arrays.stream(Language.values()).filter(each -> each.code().equals(code)).findFirst();
      if (language.isEmpty()) {
        continue;
      }
      formex
          .computeIfAbsent(row.get("version"), each -> new EnumMap<>(Language.class))
          .put(
              language.orElseThrow(),
              new Version.Formex(
                  fixity(row.find("fixities").orElse("")),
                  OffsetDateTime.parse(row.get("formexModified")).toInstant()));
    }
    return formex;
  }

  /**
   * Returns one fixity for the SHA-1 fixities of a manifestation's files, as {@code languages.rq}
   * lists them, in any order: the SHA-256 of the sorted fixities, in hex. It changes when the
   * content of any file changes, and only then. Returns null if Cellar lists none.
   */
  @Nullable String fixity(String listed) {
    var each = new TreeSet<String>();
    for (var fixity : WHITESPACE.split(listed.trim(), -1)) {
      if (!fixity.isEmpty()) {
        each.add(fixity.toLowerCase(Locale.ROOT));
      }
    }
    if (each.isEmpty()) {
      return null;
    }
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(String.join(" ", each).getBytes(StandardCharsets.US_ASCII)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("Every JDK has SHA-256", e);
    }
  }

  /**
   * Reads the answer to {@code titles.rq} as the titles of the act, by language. It keeps official
   * languages only. It throws an {@code IllegalArgumentException} if one language has two titles.
   */
  private static Map<Language, String> titles(SparqlResult answer) {
    var titles = new EnumMap<Language, String>(Language.class);
    for (var row : answer.rows()) {
      var code = row.get("code");
      Arrays.stream(Language.values())
          .filter(language -> language.code().equals(code))
          .findFirst()
          .ifPresent(language -> {
            if (titles.put(language, row.get("title")) != null) {
              throw new IllegalArgumentException("several titles in " + code);
            }
          });
    }
    return titles;
  }

  private static List<String> distinct(SparqlResult result, String variable) {
    return result.rows().stream()
        .flatMap(r -> r.find(variable).stream())
        .distinct()
        .sorted()
        .toList();
  }

  /** Returns the ends of validity in the answer to {@code act.rq}, without 9999-12-31. */
  private static List<AnEndForAPart.End> ends(SparqlResult work) {
    return work.rows().stream()
        .flatMap(r ->
            r.find("endOfValidity").stream()
                .map(day ->
                    new AnEndForAPart.End(LocalDate.parse(day), r.find("endComment").orElse(""))))
        .filter(end -> !end.day().equals(OPEN))
        .distinct()
        .toList();
  }

  private static List<LocalDate> dates(SparqlResult result, String variable) {
    return distinct(result, variable).stream().map(LocalDate::parse).toList();
  }

  /**
   * Reads an {@code xsd:boolean} as SPARQL JSON writes it. True is {@code "true"}, or {@code "1"}
   * from Virtuoso.
   */
  private static boolean isTrue(@Nullable String value) {
    return "true".equals(value) || "1".equals(value);
  }
}
