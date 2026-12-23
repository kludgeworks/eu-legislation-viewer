// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedDays;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistoryOfAProvision;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Link;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * The head of the Compare page: the two days of the comparison, and the amending acts between them.
 * The page shows days only. It does not name the versions that give the texts. It builds no
 * sentence: the words are in the bundle.
 *
 * <p>The acts are the amending acts that the text of the To day includes and the text of the From
 * day does not ({@link TheHistory#comparedDays}), that amend the act. For one provision, they are
 * those of them that changed the provision, {@link TheHistoryOfAProvision}. The line leaves out the
 * corrigenda, and the acts that change only the text in other languages.
 *
 * <p>For one provision, the page also lists the steps between the two days, oldest first: one line
 * for each change, as the history of the provision on Read has it ({@link ProvisionView}).
 *
 * @param heading the heading of the page: "767/2008 on two days", or "Article 6(2) of 767/2008 on
 *     two days" where the page is limited to one provision
 * @param days the two days: "From 2 August 2021 to 17 November 2026."
 * @param picker the day control, with the two days. It keeps the provision that the page is limited
 *     to. With one day, it goes to the history of the act.
 * @param said how many amending acts changed the act or the provision between the days, and the
 *     acts, each a link to its page. Null where a day is before the first text of the act.
 * @param whole the address of the comparison of the whole act on the two days. Null where the page
 *     shows the whole act.
 * @param steps the changes of the provision between the two days, oldest first. Empty for the whole
 *     act.
 */
public record CompareView(
    Message heading,
    Message days,
    DayView picker,
    @Nullable Message said,
    @Nullable String whole,
    List<ProvisionView.Line> steps) {
  private static final String ACT = "act";

  public CompareView {
    steps = List.copyOf(steps);
  }

  /**
   * Returns the head of the comparison of the law on {@code fromDay} with the law on {@code toDay},
   * on {@code today}, from {@code compared}: what the comparison covers.
   *
   * @param occurrence the eId of the provision that the page is limited to, or null
   * @param cite how the page cites an act that the act names
   * @param plain how the page cites an act by its number alone
   */
  public static CompareView of(
      ComparedDays compared,
      LocalDate fromDay,
      LocalDate toDay,
      @Nullable String occurrence,
      LocalDate today,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var overTime = compared.overTime();
    var act = overTime.act();
    var language = overTime.language();
    var eli = eli(act);
    var provision = compared.provision();
    var name = provision == null ? null : provision.name();
    var changed = compared.acts();
    var kept = toDay.equals(today) ? null : toDay;
    var said =
        Message.of("compare.acts")
            .with("count", changed.size())
            .with(
                "acts",
                changed.stream()
                    .map(each ->
                        Link.naming(Links.amending(eli, each, kept, language), cite.apply(each)))
                    .toList());
    return new CompareView(
        heading(plain.apply(act.id()), occurrence, name),
        days(fromDay, toDay),
        DayView.of(
            overTime,
            toDay,
            fromDay,
            Links.history(eli, null, language),
            Links.compare(eli, language),
            occurrence,
            cite),
        occurrence == null
            ? said.with("subject", plain.apply(act.id()))
            : name == null
                ? said.with("subject", Message.of("compare.subject.thisProvision"))
                : said.with("subject", name),
        occurrence == null ? null : Links.compare(eli, fromDay, toDay, language),
        provision == null
            ? List.of()
            : ProvisionView.steps(provision, today, changed, cite, plain));
  }

  /**
   * Returns the head of a comparison whose From, {@code fromDay}, is a day before the first text of
   * {@code act}. It has the days and no acts: a panel in place of the differences says why. {@code
   * cite} gives how the page cites an act that the act names, and {@code plain} how it cites an act
   * by its number alone.
   */
  public static CompareView before(
      ActOverTime overTime,
      LocalDate fromDay,
      LocalDate toDay,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var act = overTime.act();
    var language = overTime.language();
    return new CompareView(
        heading(plain.apply(act.id()), null, null),
        days(fromDay, toDay),
        DayView.of(
            overTime,
            toDay,
            fromDay,
            Links.history(eli(act), null, language),
            Links.compare(eli(act), language),
            null,
            cite),
        null,
        null,
        List.of());
  }

  private static Message heading(String cited, @Nullable String occurrence, @Nullable String name) {
    if (occurrence == null) {
      return Message.of("compare.heading").with(ACT, cited);
    }
    return name == null
        ? Message.of("compare.heading.provision.unnamed").with(ACT, cited)
        : Message.of("compare.heading.provision").with("provision", name).with(ACT, cited);
  }

  private static Message days(LocalDate fromDay, LocalDate toDay) {
    return Message.of("compare.days").with("from", fromDay).with("to", toDay);
  }

  private static Eli eli(Act act) {
    return Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
  }
}
