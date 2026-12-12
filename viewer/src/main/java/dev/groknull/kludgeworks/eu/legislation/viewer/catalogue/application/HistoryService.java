// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.AmendingHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CataloguedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedDays;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Lookups;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Today;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Gives the history of an act. It gets what the rules need and that a request does not have: the
 * act, today, and the texts that are built. It decides nothing about the law: {@link ActOverTime}
 * and {@link History} apply the rules.
 */
@Service
public class HistoryService implements Histories {
  private final Lookups lookups;
  private final Texts texts;
  private final Laws laws;
  private final Today today;

  public HistoryService(Lookups lookups, Texts texts, Laws laws, Today today) {
    this.lookups = lookups;
    this.texts = texts;
    this.laws = laws;
    this.today = today;
  }

  @Override
  public History between(ActIdentifier id, Language language, LocalDate from, LocalDate to) {
    var act = CataloguedActs.act(lookups, id);
    var earlier = from.isBefore(to) ? from : to;
    var later = from.isBefore(to) ? to : from;
    var history = ActOverTime.of(act, language).on(later, today());
    return earlier.equals(later)
        ? history
        : history.between(earlier, laws.of(act, language, built(act, language)));
  }

  @Override
  public History of(ActIdentifier id, Language language, LocalDate day) {
    return overTime(id, language).on(day, today());
  }

  @Override
  public ActOverTime overTime(ActIdentifier id, Language language) {
    return overTime(CataloguedActs.act(lookups, id), language);
  }

  @Override
  public ActOverTime overTime(Act act, Language language) {
    return ActOverTime.of(act, language);
  }

  private Optional<ProvisionOnADay> provision(
      Act act, Language language, LocalDate day, ProvisionId provision) {
    if (act.timeline().startsAfter(day)) {
      return Optional.empty();
    }
    var texts = built(act, language);
    return laws.versionOn(act, day, language)
        .flatMap(reading ->
            Optional.ofNullable(texts.get(reading))
                .filter(text -> text.has(provision))
                .map(text ->
                    ProvisionOnADay.of(overTime(act, language), reading, provision, texts, day)));
  }

  @Override
  public Optional<ProvisionOnADay> provision(
      ActIdentifier id, Language language, LocalDate day, ProvisionId provision) {
    return provision(CataloguedActs.act(lookups, id), language, day, provision);
  }

  @Override
  public ComparedDays compared(
      ActOverTime overTime,
      Version from,
      Version to,
      @Nullable String occurrence,
      LocalDate toDay,
      Map<Version, TextTags> texts) {
    return ComparedDays.of(overTime, from, to, occurrence, toDay, texts);
  }

  @Override
  public Optional<AmendingHistory> amending(
      ActIdentifier id, ActIdentifier amending, Language language, LocalDate day) {
    var act = CataloguedActs.act(lookups, id);
    return Optional.of(amending)
        .filter(ActOverTime.amendingActsOf(act, language)::contains)
        .map(each -> AmendingHistory.of(act, each, language, day, today(), built(act, language)));
  }

  private LocalDate today() {
    return today.today();
  }

  /** Returns the tags of the texts of {@code act} in {@code language} that are built. */
  private Map<Version, TextTags> built(Act act, Language language) {
    return texts.tags(texts.preparation(act, language));
  }
}
