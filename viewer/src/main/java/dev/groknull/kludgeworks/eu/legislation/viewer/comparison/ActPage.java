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
import java.util.Objects;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The text after the selected act and the facts that belong with it.
 *
 * @param outline the outline of the later text, with the provisions that have a change marked
 * @param withAHistory the provisions of the later text that have a history to open: the live
 *     provisions with a change of their own by an act that the text includes, the kept deletions
 *     whose history names an act, and the title if it has a history ({@code
 *     Histories.provisionsWithAHistory}). Empty if the text is not ready.
 */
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
    List<ProvisionId> withAHistory,
    List<ActLine> amendingActs,
    List<Reference> corrigenda,
    Set<Language> languages) {
  public ActPage {
    changes = List.copyOf(changes);
    outline = List.copyOf(outline);
    withAHistory = List.copyOf(withAHistory);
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

  @ValueObject
  public record Reference(ActIdentifier act, String cited, URI eurLex) {}

  @ValueObject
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

  @ValueObject
  public record StoredText(Version version, TextId id) {}

  @ValueObject
  public record Ready(@Nullable StoredText earlier, StoredText later) implements Texts {}

  /**
   * The text after the selected act as it reads, without the changes of a comparison.
   *
   * @param text the stored text
   * @param element its legal text
   */
  @ValueObject
  public record PlainText(StoredText text, Element element) {}

  @ValueObject
  public record Preparing(Preparation preparation) implements Texts {}

  /**
   * The texts of the page are not known, because a text failed.
   *
   * @param version the version whose text failed
   * @param before the act whose page reads a text before that version: the last act in the list of
   *     amending acts whose first text comes before it. Null if none.
   * @param after the first act in the list of amending acts whose first text comes after that
   *     version. Null if none.
   */
  @ValueObject
  public record Failed(
      Preparation preparation, Version version, @Nullable ActLine before, @Nullable ActLine after)
      implements Texts {}

  @ValueObject
  public record NoText() implements Texts {}

  /** One difference at its position in the text, with the acts that made or may have made it. */
  @ValueObject
  public record Change(
      Difference difference,
      List<ByAct> madeBy,
      List<ByAct> oneOf,
      MadeBy.@Nullable Appeared appeared,
      Modification without,
      boolean counts)
      implements ActText.Counted {
    public Change {
      madeBy = List.copyOf(madeBy);
      oneOf = List.copyOf(oneOf);
    }

    public DifferenceId id() {
      return DifferenceId.of(difference);
    }

    /** Returns the acts that made the change, in their order. Empty if none is known. */
    public List<Reference> acts() {
      return madeBy.stream().map(ByAct::reference).distinct().toList();
    }

    /**
     * Returns the acts of which one made the change, when the data does not tell which. Empty if
     * the acts that made it are known.
     */
    public List<Reference> possibleActs() {
      return oneOf.stream().map(ByAct::reference).distinct().toList();
    }

    /**
     * Returns the days from which the change applies where they are not the day of the act that
     * made it, the first day first. Empty if the change applies from the day of its act.
     */
    public List<LocalDate> differentDays() {
      return madeBy.stream()
          .map(ByAct::differentDay)
          .filter(Objects::nonNull)
          .distinct()
          .sorted()
          .toList();
    }
  }

  /**
   * An act's modification and the available facts about its application.
   *
   * @param applicability when the change applies, with the clause that sets its day. Null where the
   *     data says nothing.
   * @param different when the change applies, where it is not the day from which the act applies in
   *     general ({@link ActLine#appliesFrom}): a different day, more than one day of which the data
   *     does not say which, or a clause that sets the day by an event, without a day. Null where
   *     the change applies from the general day, or where the data says nothing.
   */
  @ValueObject
  public record ByAct(
      Reference reference,
      Modification modification,
      @Nullable Applicability applicability,
      @Nullable Applying different) {

    /** Returns the day from which the change applies, if it is one day and not the general day. */
    public @Nullable LocalDate differentDay() {
      return switch (different) {
        case Applying.From from -> from.day();
        case null, default -> null;
      };
    }
  }

  @ValueObject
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

  /** The kind and number of a provision as the legal text cites it. */
  @ValueObject
  public record Citation(String kind, String number) {}

  /** The wording and attribution of an opened change. */
  public sealed interface Wording permits OpenChange, HistoricalChange {
    Citation citation();

    @Nullable Element before();

    @Nullable Element after();

    List<ByAct> madeBy();

    List<ByAct> oneOf();

    Modification modificationWithoutAnAct();
  }

  /** The wording on each side in the stored text. An insertion or deletion has one side. */
  @ValueObject
  public record OpenChange(
      Change change, Citation citation, @Nullable Element before, @Nullable Element after)
      implements Wording {
    @Override
    public List<ByAct> madeBy() {
      return change.madeBy();
    }

    @Override
    public List<ByAct> oneOf() {
      return change.oneOf();
    }

    @Override
    public Modification modificationWithoutAnAct() {
      return change.without();
    }

    public ProvisionId provision() {
      return ProvisionId.ofPath(change.id().path());
    }
  }

  /** The wording of a provision before and after one act in its history. */
  @ValueObject
  public record HistoricalChange(
      Citation citation, @Nullable Element before, @Nullable Element after, List<ByAct> madeBy)
      implements Wording {
    public HistoricalChange {
      madeBy = List.copyOf(madeBy);
    }

    @Override
    public List<ByAct> oneOf() {
      return List.of();
    }

    @Override
    public Modification modificationWithoutAnAct() {
      return Modification.AMENDED;
    }
  }

  /**
   * The acts that changed a provision.
   *
   * @param text the text that has the provision
   */
  @ValueObject
  public record History(
      ProvisionId provision, StoredText text, Citation citation, List<HistoryEntry> changes) {
    public History {
      changes = List.copyOf(changes);
    }
  }

  /**
   * An act in the history of a provision.
   *
   * @param applicability when its changes there apply, with the clause that sets the day. Null
   *     where the data says nothing.
   * @param holder the provision that holds the provision, where the act made its change. Null if
   *     the act changed the provision itself.
   */
  @ValueObject
  public record HistoryEntry(
      Reference reference,
      List<Modification> modifications,
      @Nullable Applicability applicability,
      @Nullable Citation holder) {
    public HistoryEntry {
      modifications = List.copyOf(modifications);
    }
  }
}
