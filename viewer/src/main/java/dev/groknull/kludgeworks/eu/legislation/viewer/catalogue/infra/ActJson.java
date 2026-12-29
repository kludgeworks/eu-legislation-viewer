// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes an {@link Act} as one JSON document, and reads it back. The record of each object in the
 * document lists its fields: {@code Document} is the act.
 *
 * <p>Every field is always present. A value that can be null is then {@code null}. An empty list is
 * {@code []}, and an empty object is {@code {}}. A CELEX, an ELI path, a language code (for example
 * {@code ENG}) and a location code are plain strings. An enum is its constant's name. A date is
 * {@code yyyy-MM-dd}. An instant is ISO 8601, written with {@code Z}. An offset is read too. Lists
 * keep their order. The order of an object's keys does not matter.
 */
public final class ActJson {
  private static final JsonMapper MAPPER =
      JsonMapper.builder()
          .disable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
          .disable(EnumFeature.WRITE_ENUMS_USING_TO_STRING)
          .disable(EnumFeature.READ_ENUMS_USING_TO_STRING)
          .build();

  private ActJson() {}

  /** Returns {@code act} as a JSON document. */
  public static String toJson(Act act) {
    return MAPPER.writeValueAsString(Document.of(act));
  }

  /** Returns the act of a document that {@link #toJson} wrote. */
  public static Act act(String json) {
    return MAPPER.readValue(json, Document.class).toAct();
  }

  /**
   * The act.
   *
   * <ul>
   *   <li>{@code celex}: string
   *   <li>{@code eli}: string, or null
   *   <li>{@code type}: the resource type's code, for example {@code REG_IMPL}
   *   <li>{@code titles}: object, language to title; or {}
   *   <li>{@code dateOfDocument}: date, or null
   *   <li>{@code inForce}: boolean
   *   <li>{@code endOfValidity}: date, or null
   *   <li>{@code repealedBy}: list of CELEX; or []
   *   <li>{@code versions}: list of versions, by date, the original first on a shared day; never
   *       empty
   *   <li>{@code dates}: list of the act's own dates; or []
   *   <li>{@code amendingDates}: object, CELEX to a list of act dates; or {}
   *   <li>{@code amendments}: list of amendments; or []
   *   <li>{@code publications}: object, CELEX to a publication; or {}
   * </ul>
   */
  private record Document(
      String celex,
      @Nullable String eli,
      String type,
      Map<Language, String> titles,
      @Nullable LocalDate dateOfDocument,
      boolean inForce,
      @Nullable LocalDate endOfValidity,
      List<String> repealedBy,
      List<VersionJson> versions,
      List<DateJson> dates,
      Map<String, List<DateJson>> amendingDates,
      List<AmendmentJson> amendments,
      Map<String, PublicationJson> publications) {

    static Document of(Act act) {
      return new Document(
          act.id().celex(),
          path(act.eli()),
          act.type().code(),
          sorted(act.titles()),
          act.dateOfDocument(),
          act.inForce(),
          act.endOfValidity(),
          celexes(act.repealedBy()),
          act.timeline().versions().stream().map(VersionJson::of).toList(),
          act.dates().own().stream().map(DateJson::of).toList(),
          byCelex(act.dates().amending(), list -> list.stream().map(DateJson::of).toList()),
          act.amendments().stream().map(AmendmentJson::of).toList(),
          byCelex(act.publications(), PublicationJson::of));
    }

    Act toAct() {
      var id = new ActIdentifier(celex);
      return new Act(
          id,
          ActJson.eli(eli),
          new ResourceType(type),
          titles,
          dateOfDocument,
          inForce,
          endOfValidity,
          identifiers(repealedBy),
          new Timeline(versions.stream().map(VersionJson::toVersion).toList()),
          new ActDates(
              id,
              dates.stream().map(DateJson::toDate).toList(),
              byIdentifier(amendingDates, list -> list.stream().map(DateJson::toDate).toList())),
          amendments.stream().map(AmendmentJson::toAmendment).toList(),
          byIdentifier(publications, PublicationJson::toPublication));
    }
  }

  /**
   * A version.
   *
   * <ul>
   *   <li>{@code kind}: {@code ORIGINAL} or {@code CONSOLIDATED}
   *   <li>{@code date}: date
   *   <li>{@code celex}: string, of the document that holds the text
   *   <li>{@code interim}: boolean
   *   <li>{@code integrates}: list of CELEX; or []
   *   <li>{@code languages}: list of language codes, in the order of {@link Language}; or []
   *   <li>{@code formex}: object, language to {@code {"fixity": string or null, "modified":
   *       instant}}; or {}
   * </ul>
   */
  private record VersionJson(
      Version.Kind kind,
      LocalDate date,
      String celex,
      boolean interim,
      List<String> integrates,
      List<Language> languages,
      Map<Language, Version.Formex> formex) {

    static VersionJson of(Version version) {
      return new VersionJson(
          version.kind(),
          version.date(),
          version.celex(),
          version.interim(),
          celexes(version.integrates()),
          ordered(version.languages()),
          sorted(version.formex()));
    }

    Version toVersion() {
      return new Version(
          kind, date, celex, interim, identifiers(integrates), Set.copyOf(languages), formex);
    }
  }

  /**
   * An act date.
   *
   * <ul>
   *   <li>{@code date}: date, or null
   *   <li>{@code kind}: an {@link ActDate.Kind}
   *   <li>{@code forPart}: boolean
   *   <li>{@code provisional}: boolean
   *   <li>{@code source}: an {@link ActDate.Source}
   *   <li>{@code clause}: a clause, never null
   * </ul>
   */
  private record DateJson(
      @Nullable LocalDate date,
      ActDate.Kind kind,
      boolean forPart,
      boolean provisional,
      ActDate.Source source,
      ClauseJson clause) {

    static DateJson of(ActDate date) {
      return new DateJson(
          date.date(),
          date.kind(),
          date.forPart(),
          date.provisional(),
          date.source(),
          ClauseJson.of(date.clause()));
    }

    ActDate toDate() {
      return new ActDate(date, kind, forPart, provisional, clause.toClause(), source);
    }
  }

  /**
   * The clause of an act date.
   *
   * <ul>
   *   <li>{@code from}: an {@link ActDate.Anchor}, or null
   *   <li>{@code days}: integer, or null
   *   <li>{@code provisions}: list of strings such as {@code "ARTICLE 2"}, {@code "ANNEX II"} or
   *       {@code "ANNEX"}; or []
   *   <li>{@code amendedBy}: list of CELEX; or []
   *   <li>{@code setBy}: list of CELEX; or []
   *   <li>{@code text}: string, which can be empty
   * </ul>
   */
  private record ClauseJson(
      ActDate.@Nullable Anchor from,
      @Nullable Integer days,
      List<String> provisions,
      List<String> amendedBy,
      List<String> setBy,
      String text) {

    static ClauseJson of(ActDate.Clause clause) {
      return new ClauseJson(
          clause.from(),
          clause.days(),
          clause.provisions().stream().map(ActDate.Provision::toString).toList(),
          celexes(clause.amendedBy()),
          celexes(clause.setBy()),
          clause.text());
    }

    ActDate.Clause toClause() {
      return new ActDate.Clause(
          from,
          days,
          provisions.stream().map(ActDate.Provision::parse).toList(),
          identifiers(amendedBy),
          identifiers(setBy),
          text);
    }
  }

  /**
   * An amendment.
   *
   * <ul>
   *   <li>{@code act}: CELEX of the amending act
   *   <li>{@code location}: location code
   *   <li>{@code place}: the place in words
   *   <li>{@code role}: an {@link Amendment.Role}
   *   <li>{@code from}: date, or null
   *   <li>{@code until}: date, or null
   *   <li>{@code languages}: list of language codes, in the order of {@link Language}; [] for all
   *       the language versions
   * </ul>
   */
  private record AmendmentJson(
      String act,
      String location,
      String place,
      Amendment.Role role,
      @Nullable LocalDate from,
      @Nullable LocalDate until,
      List<Language> languages) {

    static AmendmentJson of(Amendment amendment) {
      return new AmendmentJson(
          amendment.act().celex(),
          amendment.location().code(),
          amendment.place().words(),
          amendment.role(),
          amendment.from(),
          amendment.until(),
          ordered(amendment.languages()));
    }

    Amendment toAmendment() {
      return new Amendment(
          new ActIdentifier(act),
          new Location(location),
          new Place(place),
          role,
          from,
          until,
          Set.copyOf(languages));
    }
  }

  /**
   * A publication.
   *
   * <ul>
   *   <li>{@code eli}: string, or null
   *   <li>{@code titles}: object, language to title; or {}
   *   <li>{@code journal}: null, or {@code {"series": string, "number": string or null, "issue":
   *       integer or null, "published": date}}
   * </ul>
   */
  private record PublicationJson(
      @Nullable String eli, Map<Language, String> titles, Publication.@Nullable Journal journal) {

    static PublicationJson of(Publication publication) {
      return new PublicationJson(
          path(publication.eli()), sorted(publication.titles()), publication.journal());
    }

    Publication toPublication() {
      return new Publication(ActJson.eli(eli), titles, journal);
    }
  }

  private static @Nullable String path(@Nullable Eli eli) {
    return eli == null ? null : eli.path();
  }

  private static @Nullable Eli eli(@Nullable String path) {
    return path == null ? null : new Eli(path);
  }

  private static List<String> celexes(List<ActIdentifier> acts) {
    return acts.stream().map(ActIdentifier::celex).toList();
  }

  private static List<ActIdentifier> identifiers(List<String> celexes) {
    return celexes.stream().map(ActIdentifier::new).toList();
  }

  private static List<Language> ordered(Set<Language> languages) {
    return languages.stream().sorted().toList();
  }

  private static <V> Map<Language, V> sorted(Map<Language, V> map) {
    return new TreeMap<>(map);
  }

  private static <V, J> Map<String, J> byCelex(Map<ActIdentifier, V> map, Function<V, J> value) {
    return map.entrySet().stream()
        .collect(
            Collectors.toMap(
                e -> e.getKey().celex(),
                e -> value.apply(e.getValue()),
                (first, second) -> first,
                TreeMap::new));
  }

  private static <J, V> Map<ActIdentifier, V> byIdentifier(
      Map<String, J> map, Function<J, V> value) {
    return map.entrySet().stream()
        .collect(
            Collectors.toUnmodifiableMap(
                e -> new ActIdentifier(e.getKey()), e -> value.apply(e.getValue())));
  }
}
