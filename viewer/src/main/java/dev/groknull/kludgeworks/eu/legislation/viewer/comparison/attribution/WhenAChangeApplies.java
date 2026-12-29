// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability.Applies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability.Corrects;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The metarule of the feature "When a change applies". The date itself comes from the dates of the
 * act: the catalogue's rule date-from-the-act.
 */
public record WhenAChangeApplies(
    ActIdentifier amending,
    boolean forAPart,
    List<ActDate> datesOfTheAct,
    List<Amendment> amendments,
    Version from,
    Version to)
    implements Rule<Set<LocalDate>> {

  public WhenAChangeApplies {
    datesOfTheAct = List.copyOf(datesOfTheAct);
    amendments = List.copyOf(amendments);
  }

  @Override
  public Set<LocalDate> answer() {
    return new TheDaysOfAChange.TheDaysOfAPart(forAPart, datesOfTheAct, from, to)
        .answer()
        .orElseGet(
            () -> new TheDaysOfAChange.AStaleDayOfCellar(amending, amendments, from).answer());
  }

  /**
   * {@snippet
   *  lang="properties" file="comparison/when-a-change-applies.feature" region="the-clause-of-the-date"
   * }
   */
  record TheClauseOfTheDate(ActIdentifier amending, Applying applying)
      implements Rule<Optional<Applicability>> {

    @Override
    public Optional<Applicability> answer() {
      var provisions = new LinkedHashSet<ActDate.Provision>();
      var amendedBy = new LinkedHashSet<ActIdentifier>();
      var setBy = new LinkedHashSet<ActIdentifier>();
      for (var date : applying.dates()) {
        provisions.addAll(date.clause().provisions());
        amendedBy.addAll(date.clause().amendedBy());
        setBy.addAll(date.clause().setBy());
      }
      if (applying instanceof Applying.SetBy && provisions.isEmpty()) {
        return Optional.empty();
      }
      return Optional.of(
          new Applies(
              amending,
              applying,
              List.copyOf(provisions),
              List.copyOf(amendedBy),
              List.copyOf(setBy)));
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="comparison/when-a-change-applies.feature" region="corrigendum-corrects-from-the-start"
   * }
   *
   * @param firstIn the day of the first text between the two days that has the corrigendum. Null if
   *     none has it.
   */
  record CorrigendumCorrectsFromTheStart(
      ActIdentifier corrigendum,
      ActIdentifier corrected,
      List<ActDate> datesOfTheCorrectedAct,
      @Nullable LocalDate firstIn)
      implements Rule<Corrects> {
    CorrigendumCorrectsFromTheStart {
      datesOfTheCorrectedAct = List.copyOf(datesOfTheCorrectedAct);
    }

    @Override
    public Corrects answer() {
      var dated = datesOfTheCorrectedAct.stream().filter(date -> date.date() != null).toList();
      var applying =
          dated.stream().filter(date -> date.kind() != ActDate.Kind.ENTRY_INTO_FORCE).toList();
      var start =
          (applying.isEmpty() ? dated : applying)
              .stream().map(ActDate::date).filter(Objects::nonNull).min(Comparator.naturalOrder());
      return new Corrects(corrigendum, corrected, start.orElse(null), firstIn);
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="comparison/when-a-change-applies.feature" region="a-day-apart-from-the-act"
   * }
   *
   * @param wholeAct the day from which the whole act applies. Null if the data does not tell it.
   */
  record ADayApartFromTheAct(Applying applying, @Nullable LocalDate wholeAct)
      implements Rule<Optional<Applying>> {

    @Override
    public Optional<Applying> answer() {
      return switch (applying) {
        case Applying.From from ->
            from.day().equals(wholeAct) ? Optional.empty() : Optional.of(from);
        case Applying.InForce ignored -> Optional.empty();
        case Applying.FromMoreThanOneDay parts -> Optional.of(parts);
        case Applying.SetBy event -> Optional.of(event);
      };
    }
  }
}
