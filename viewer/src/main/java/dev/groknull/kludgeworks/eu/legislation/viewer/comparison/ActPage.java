// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/** The text after the selected act and the facts that belong with it. */
@ValueObject
public record ActPage(
    ActIdentifier act,
    Language language,
    @Nullable String title,
    URI eurLex,
    ActLine selected,
    @Nullable ActLine comparedWith,
    Texts texts,
    List<Change> changes,
    List<Section> outline,
    List<ActLine> amendingActs,
    List<Reference> corrigenda,
    Set<Language> languages) {
  public ActPage {
    changes = List.copyOf(changes);
    outline = List.copyOf(outline);
    amendingActs = List.copyOf(amendingActs);
    corrigenda = List.copyOf(corrigenda);
    languages = Set.copyOf(languages);
  }

  public int count() {
    return Math.toIntExact(changes.stream().filter(Change::counts).count());
  }

  public boolean unamended() {
    return amendingActs.isEmpty();
  }

  public record Reference(ActIdentifier act, String cited, URI eurLex) {}

  public record ActLine(
      Reference reference,
      @Nullable String title,
      boolean adopted,
      @Nullable LocalDate appliesFrom,
      List<ActDate> applicationClauses,
      @Nullable LocalDate entryIntoForce,
      boolean selected) {
    public ActLine {
      applicationClauses = List.copyOf(applicationClauses);
    }
  }

  public sealed interface Texts {}

  public record StoredText(Version version, TextId id) {}

  public record Ready(@Nullable StoredText earlier, StoredText later) implements Texts {}

  public record Preparing(Preparation preparation) implements Texts {}

  public record Failed(Preparation preparation) implements Texts {}

  public record NoText() implements Texts {}

  /** One difference at its position in the text, with the acts that made or may have made it. */
  public record Change(
      Difference difference,
      List<ByAct> madeBy,
      List<ByAct> oneOf,
      Attributed.@Nullable Appeared appeared,
      boolean counts) {
    public Change {
      madeBy = List.copyOf(madeBy);
      oneOf = List.copyOf(oneOf);
    }

    public DifferenceId id() {
      return DifferenceId.of(difference);
    }
  }

  /** An act's modification and the available facts about its application. */
  public record ByAct(
      Reference reference,
      Modification modification,
      @Nullable Applicability applicability,
      @Nullable LocalDate differentDay) {}

  public record Section(
      String eId,
      String kind,
      String number,
      String heading,
      boolean changed,
      boolean holdsChanges,
      List<Section> children) {
    public Section {
      children = List.copyOf(children);
    }
  }

  /** The wording on each side in the stored text. An insertion or deletion has one side. */
  public record OpenChange(Change change, @Nullable Element before, @Nullable Element after) {}

  public record History(ProvisionId provision, List<HistoryEntry> changes) {
    public History {
      changes = List.copyOf(changes);
    }
  }

  public record HistoryEntry(
      Reference reference, List<Modification> modifications, @Nullable Applying applying) {
    public HistoryEntry {
      modifications = List.copyOf(modifications);
    }
  }
}
