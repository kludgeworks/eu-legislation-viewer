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

/**
 * The text after the selected act and the facts that belong with it.
 *
 * @param outline the outline of the later text, with the provisions that have a change marked
 * @param withAHistory the provisions of the later text that have a history to open: the live
 *     provisions with a change of their own by an act that the text includes, and the title if it
 *     has a history ({@link
 *     dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionOnADay#withAHistory}).
 *     Empty if the text is not ready.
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

  /**
   * The text after the selected act as it reads, without the changes of a comparison.
   *
   * @param text the stored text
   * @param element its legal text
   */
  public record PlainText(StoredText text, Element element) {}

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
  public record ByAct(
      Reference reference,
      Modification modification,
      @Nullable Applicability applicability,
      @Nullable Applying different) {

    /** Returns the day from which the change applies, if it is one day and not the general day. */
    public @Nullable LocalDate differentDay() {
      return switch (different) {
        case Applying.From from -> from.day();
        case Applying.InForce inForce -> inForce.day();
        case null, default -> null;
      };
    }
  }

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
  public record Citation(String kind, String number) {
    public static Citation of(String kind, String number) {
      return new Citation(kind, number.strip().replaceFirst("(?<=\\d)\\.$", ""));
    }
  }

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
  public record OpenChange(Change change, @Nullable Element before, @Nullable Element after)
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
      return change.difference().modificationWithoutAnAct();
    }

    @Override
    public Citation citation() {
      var occurrence = change.difference().occurrence();
      return Citation.of(occurrence.kind(), occurrence.num());
    }

    public ProvisionId provision() {
      return ProvisionId.ofPath(change.id().path());
    }
  }

  /** The wording of a provision before and after one act in its history. */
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

  public record History(ProvisionId provision, Citation citation, List<HistoryEntry> changes) {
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
