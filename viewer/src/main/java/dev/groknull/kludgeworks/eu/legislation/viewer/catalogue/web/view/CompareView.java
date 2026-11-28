// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedDays;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistoryOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Link;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * The head of the Compare page: the two days of the comparison, and the amending acts between them.
 * The page shows days only. It does not name the versions that give the texts.
 *
 * <p>The head shows:
 *
 * <ul>
 *   <li>a heading: "767/2008 on two days", or "Article 6(2) of 767/2008 on two days" where the page
 *       is limited to one provision
 *   <li>the day control, with the two days
 *   <li>one line with the amending acts between the two days: "From 2 August 2021 to 17 November
 *       2026. 2 amending acts changed Article 6(2) between these days: 2021/1152 and 2024/1356."
 *       Each act is a link to its page.
 * </ul>
 *
 * <p>The acts are the amending acts that the text of the To day includes and the text of the From
 * day does not, {@link Act#integratedBetween} and {@link TheHistoryOfAnAct#amendingActs}. For one
 * provision, they are those of them that changed the provision, {@link
 * TheHistoryOfAnAct#historyOfAProvision}. The line leaves out the corrigenda, and the acts that
 * change only the text in other languages.
 *
 * <p>For one provision, the page also lists the steps between the two days, oldest first: one line
 * for each change, as the history of the provision on Read has it ({@link ProvisionView}). A link
 * opens the comparison of the whole act on the same two days.
 *
 * <p>It builds no sentence: the words are in the bundle.
 *
 * @param heading the heading of the page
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
   */
  public static CompareView of(
      ComparedDays compared,
      LocalDate fromDay,
      LocalDate toDay,
      @Nullable String occurrence,
      LocalDate today) {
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
                        Link.naming(Links.amending(eli, each, kept, language), act.cited(each)))
                    .toList());
    return new CompareView(
        heading(act, occurrence, name),
        days(fromDay, toDay),
        DayView.of(
            overTime,
            toDay,
            fromDay,
            Links.history(eli, null, language),
            Links.compare(eli, language),
            occurrence),
        occurrence == null
            ? said.with("subject", act.id().cited())
            : name == null
                ? said.with("subject", Message.of("compare.subject.thisProvision"))
                : said.with("subject", name),
        occurrence == null ? null : Links.compare(eli, fromDay, toDay, language),
        provision == null ? List.of() : ProvisionView.steps(provision, today, changed));
  }

  /**
   * Returns the head of a comparison whose From, {@code fromDay}, is a day before the first text of
   * {@code act}. It has the days and no acts: a panel in place of the differences says why.
   */
  public static CompareView before(ActOverTime overTime, LocalDate fromDay, LocalDate toDay) {
    var act = overTime.act();
    var language = overTime.language();
    return new CompareView(
        heading(act, null, null),
        days(fromDay, toDay),
        DayView.of(
            overTime,
            toDay,
            fromDay,
            Links.history(eli(act), null, language),
            Links.compare(eli(act), language),
            null),
        null,
        null,
        List.of());
  }

  private static Message heading(Act act, @Nullable String occurrence, @Nullable String name) {
    var cited = act.id().cited();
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
