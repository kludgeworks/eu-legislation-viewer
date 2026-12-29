// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import static dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.jooq.Tables.CATALOGUED_ACT;
import static dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.jooq.Tables.PREPARATION_ENTRY;
import static dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.jooq.Tables.TEXT_PROGRESS;
import static org.jooq.impl.DSL.any;
import static org.jooq.impl.DSL.arrayOverlap;
import static org.jooq.impl.DSL.currentInstant;
import static org.jooq.impl.DSL.val;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ActStore;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stores the acts in Postgres with jOOQ, each in one row of {@code catalogued_act}. The schema is
 * in {@code db/migration/catalogue}. The row's document is the whole act, as {@link ActJson} writes
 * it.
 *
 * <ul>
 *   <li>{@link #add} writes the row, unless the act is already there.
 *   <li>{@link #update} writes it again when the viewer reads the act from Cellar again. It keeps
 *       the versions that Cellar no longer lists, marked missing.
 *   <li>{@link #withdraw} takes a version out of the document.
 * </ul>
 */
@Repository
class JooqActStore implements ActStore {
  private static final JsonMapper MAPPER = JsonMapper.builder().build();

  private final DSLContext db;

  JooqActStore(DSLContext db) {
    this.db = db;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Act> find(ActIdentifier id) {
    return find(CATALOGUED_ACT.CELEX.eq(id));
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Act> find(Eli eli) {
    return find(CATALOGUED_ACT.ELI.eq(eli));
  }

  private Optional<Act> find(Condition which) {
    return db.select(CATALOGUED_ACT.DOCUMENT)
        .from(CATALOGUED_ACT)
        .where(which)
        .fetchOptional(row -> ActJson.act(row.value1().data()));
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Act> findByVersion(String celex) {
    return find(
        CATALOGUED_ACT.VERSION_CELEXES.contains(
            val(new String[] {celex}, CATALOGUED_ACT.VERSION_CELEXES)));
  }

  @Override
  @Transactional(readOnly = true)
  public Map<String, ActIdentifier> held(Collection<String> celexes) {
    if (celexes.isEmpty()) {
      return Map.of();
    }
    var asked = new HashSet<>(celexes);
    // One array parameter, however many CELEX numbers a scan read
    var listed = val(celexes.toArray(String[]::new), CATALOGUED_ACT.VERSION_CELEXES);
    var held = new HashMap<String, ActIdentifier>();
    var acts = new HashMap<String, ActIdentifier>();
    db.select(CATALOGUED_ACT.CELEX, CATALOGUED_ACT.VERSION_CELEXES)
        .from(CATALOGUED_ACT)
        .where(
            arrayOverlap(CATALOGUED_ACT.VERSION_CELEXES, listed)
                .or(CATALOGUED_ACT.CELEX.cast(String.class).eq(any(listed))))
        .forEach(row -> {
          var act = row.value1();
          for (var version : row.value2()) {
            if (asked.contains(version)) {
              held.put(version, act);
            }
          }
          if (asked.contains(act.celex())) {
            acts.put(act.celex(), act);
          }
        });
    // An act's own CELEX names that act, even where another act's version has it too
    held.putAll(acts);
    return held;
  }

  @Override
  @Transactional
  public boolean add(Act act) {
    return db.insertInto(CATALOGUED_ACT)
            .set(CATALOGUED_ACT.CELEX, act.id())
            .set(CATALOGUED_ACT.ELI, act.eli())
            .set(CATALOGUED_ACT.VERSION_CELEXES, versionCelexes(act))
            .set(CATALOGUED_ACT.DOCUMENT, document(act))
            .set(CATALOGUED_ACT.CHECKED_AT, currentInstant())
            .onConflictDoNothing()
            .execute()
        == 1;
  }

  @Override
  @Transactional(readOnly = true)
  public Map<String, Instant> missing(ActIdentifier id) {
    return db.select(CATALOGUED_ACT.MISSING)
        .from(CATALOGUED_ACT)
        .where(CATALOGUED_ACT.CELEX.eq(id))
        .fetchOptional(row -> missingSince(row.value1()))
        .orElseGet(Map::of);
  }

  @Override
  @Transactional
  public void update(Act act, Map<String, Instant> missing) {
    var row =
        db.select(CATALOGUED_ACT.DOCUMENT, CATALOGUED_ACT.MISSING)
            .from(CATALOGUED_ACT)
            .where(CATALOGUED_ACT.CELEX.eq(act.id()))
            .forUpdate()
            .fetchSingle();
    var listed = List.of(versionCelexes(act));
    var versions =
        Stream.concat(
                act.timeline().versions().stream(),
                ActJson.act(row.value1().data()).timeline().versions().stream()
                    .filter(version -> !listed.contains(version.celex())))
            .toList();
    var stored = withVersions(act, versions);
    var since = missingSince(row.value2());
    since.keySet().removeAll(listed);
    since.putAll(missing);
    since.keySet().retainAll(List.of(versionCelexes(stored)));
    db.update(CATALOGUED_ACT)
        .set(CATALOGUED_ACT.ELI, act.eli())
        .set(CATALOGUED_ACT.VERSION_CELEXES, versionCelexes(stored))
        .set(CATALOGUED_ACT.DOCUMENT, document(stored))
        .set(CATALOGUED_ACT.MISSING, json(since))
        .set(CATALOGUED_ACT.CHECKED_AT, currentInstant())
        .where(CATALOGUED_ACT.CELEX.eq(act.id()))
        .execute();
  }

  @Override
  @Transactional
  public void withdraw(ActIdentifier id, String celex) {
    db.deleteFrom(PREPARATION_ENTRY).where(PREPARATION_ENTRY.CELEX.eq(celex)).execute();
    db.deleteFrom(TEXT_PROGRESS).where(TEXT_PROGRESS.CELEX.eq(celex)).execute();
    db.select(CATALOGUED_ACT.DOCUMENT, CATALOGUED_ACT.MISSING)
        .from(CATALOGUED_ACT)
        .where(CATALOGUED_ACT.CELEX.eq(id))
        .forUpdate()
        .fetchOptional()
        .ifPresent(row -> {
          var act = ActJson.act(row.value1().data());
          var left =
              withVersions(
                  act,
                  act.timeline().versions().stream()
                      .filter(version -> !version.celex().equals(celex))
                      .toList());
          var since = missingSince(row.value2());
          since.remove(celex);
          db.update(CATALOGUED_ACT)
              .set(CATALOGUED_ACT.VERSION_CELEXES, versionCelexes(left))
              .set(CATALOGUED_ACT.DOCUMENT, document(left))
              .set(CATALOGUED_ACT.MISSING, json(since))
              .where(CATALOGUED_ACT.CELEX.eq(id))
              .execute();
        });
  }

  private static Act withVersions(Act act, List<Version> versions) {
    return new Act(
        act.id(),
        act.eli(),
        act.type(),
        act.titles(),
        act.dateOfDocument(),
        act.inForce(),
        act.endOfValidity(),
        act.repealedBy(),
        new Timeline(versions),
        act.dates(),
        act.amendments(),
        act.publications());
  }

  private static String[] versionCelexes(Act act) {
    return act.timeline().versions().stream().map(Version::celex).toArray(String[]::new);
  }

  private static JSONB document(Act act) {
    return JSONB.valueOf(ActJson.toJson(act));
  }

  private static JSONB json(Map<String, Instant> missing) {
    return JSONB.valueOf(MAPPER.writeValueAsString(missing));
  }

  private static Map<String, Instant> missingSince(JSONB json) {
    return MAPPER.readValue(json.data(), new TypeReference<Map<String, Instant>>() {});
  }
}
