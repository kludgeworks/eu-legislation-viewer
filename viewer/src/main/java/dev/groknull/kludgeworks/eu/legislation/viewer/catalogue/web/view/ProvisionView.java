// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * The history of one provision, as the Read page shows it under the provision: the acts that
 * changed it, with the state of each change on the day, and a link to each change. {@link
 * ProvisionOnADay} has what the rules give. This view puts it into words.
 *
 * @param heading the heading. For example, "History of Article 6(2)", or "History of the title".
 * @param count how many amending acts changed the provision, in words. Null if the data names no
 *     act.
 * @param lines one line for each change, newest act first
 * @param unknown what the page says where the data names no act that changed the provision. Null if
 *     it names one.
 * @param compare the address of the Compare page of the provision, for two days. Null if fewer than
 *     two amending acts changed it, and for a deleted provision or the title: Compare limits a
 *     comparison to a provision of the text only.
 */
public record ProvisionView(
    Message heading,
    @Nullable Message count,
    List<Line> lines,
    @Nullable Message unknown,
    @Nullable String compare) {

  public ProvisionView {
    lines = List.copyOf(lines);
  }

  /**
   * Returns the history of {@code provision} in words.
   *
   * @param today the date today, which gives the tense
   * @param versions the versions of the act in the language
   * @param cite how the page cites an act that the act names
   * @param plain how the page cites an act by its number alone
   */
  public static ProvisionView of(
      ProvisionOnADay provision,
      LocalDate today,
      InTheLanguage versions,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var name = provision.name();
    var lines = lines(provision, today, each -> true, cite, plain);
    var acts = provision.amendingActs();
    return new ProvisionView(
        provision.provision() instanceof ProvisionId.Title
            ? Message.of("provision.history.title")
            : name == null
                ? Message.of("provision.history.this")
                : Message.of("provision.history").with("name", name),
        lines.isEmpty() ? null : Message.of("provision.count").with("count", acts.size()),
        lines,
        lines.isEmpty() ? Message.of("provision.unknown") : null,
        acts.size() < 2 || !(provision.provision() instanceof ProvisionId.Occurrence(var eId))
            ? null
            : compare(provision, eId, versions));
  }

  /**
   * Returns the changes that {@code acts} made to {@code provision}, oldest act first, with the
   * state of each change on its day. The Compare page of one provision lists them as the steps
   * between its two days.
   */
  static List<Line> steps(
      ProvisionOnADay provision,
      LocalDate today,
      List<ActIdentifier> acts,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    return lines(provision, today, acts::contains, cite, plain).reversed();
  }

  /** Returns one line for each change of {@code provision} by an act that {@code kept} accepts. */
  private static List<Line> lines(
      ProvisionOnADay provision,
      LocalDate today,
      Predicate<ActIdentifier> kept,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var act = provision.overTime().act();
    var language = provision.overTime().language();
    var day = provision.day();
    var name = provision.name();
    var eli = Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
    var tense = day.isBefore(today) ? Tense.PAST : Tense.PRESENT;
    var on = day.equals(today) ? null : day;
    var amending =
        provision.overTime().amendingActs().stream().map(ActOverTime.Amending::act).toList();
    var lines = new HashMap<ActIdentifier, List<Line>>();
    for (var each : provision.changes()) {
      var change = each.change();
      if (!kept.test(change.act())) {
        continue;
      }
      var place = change.place().words();
      var page = href(eli, change.act(), on, language, amending);
      var linesOfAct = lines.computeIfAbsent(change.act(), _ -> new ArrayList<>());
      linesOfAct.add(
          new Line(
              cite.apply(change.act()),
              page,
              ChangeMessages.did(
                  change.role(), place.isEmpty() || place.equals(name) ? null : place),
              ChangeMessages.statement(
                  act,
                  new Cited(change.act(), plain.apply(change.act())),
                  each.onTheDay().appliesFrom(),
                  each.onTheDay().state().state(),
                  each.onTheDay().whole(),
                  tense),
              Tone.of(each.onTheDay().state().state()),
              amending.contains(change.act())
                  ? page
                      + "#"
                      + URLEncoder.encode(AmendingPage.anchor(change), StandardCharsets.UTF_8)
                  : null));
    }
    for (var each : provision.deletions()) {
      if (!kept.test(each.act())) {
        continue;
      }
      var linesOfAct = lines.computeIfAbsent(each.act(), _ -> new ArrayList<>());
      linesOfAct.add(
          new Line(
              cite.apply(each.act()),
              href(eli, each.act(), on, language, amending),
              ChangeMessages.did(Amendment.Role.DELETION, null),
              ChangeMessages.statement(
                  act,
                  new Cited(each.act(), plain.apply(each.act())),
                  each.onTheDay().appliesFrom(),
                  each.onTheDay().state().state(),
                  each.onTheDay().whole(),
                  tense),
              Tone.of(each.onTheDay().state().state()),
              null));
    }
    for (var each : provision.tagging()) {
      if (!kept.test(each.act())) {
        continue;
      }
      var corrigendum = each.act().corrigendum();
      var linesOfAct = lines.computeIfAbsent(each.act(), _ -> new ArrayList<>());
      linesOfAct.add(
          new Line(
              cite.apply(each.act()),
              href(eli, each.act(), on, language, amending),
              Message.of(corrigendum ? "change.corrected" : "change.changed"),
              corrigendum
                  ? null
                  : ChangeMessages.statement(
                      act,
                      new Cited(each.act(), plain.apply(each.act())),
                      each.onTheDay().appliesFrom(),
                      each.onTheDay().state().state(),
                      each.onTheDay().whole(),
                      tense),
              corrigendum ? null : Tone.of(each.onTheDay().state().state()),
              null));
    }
    return provision.history().acts().stream()
        .flatMap(each -> lines.getOrDefault(each, List.of()).stream())
        .toList();
  }

  /**
   * Returns the address of the page that shows what {@code each} did: the page of an amending act,
   * or the list of the corrigenda in the history. Null for any other act.
   */
  private static @Nullable String href(
      Eli eli,
      ActIdentifier each,
      @Nullable LocalDate kept,
      Language language,
      List<ActIdentifier> amending) {
    if (amending.contains(each)) {
      return Links.amending(eli, each, kept, language);
    }
    return each.corrigendum() ? Links.history(eli, kept, language) + "#corrigenda" : null;
  }

  /**
   * Returns the address of the comparison that shows the wording of the provision before the first
   * of its amending acts and after the last. It starts at the version before the first version that
   * integrates one of the acts. It ends at the last version that integrates one of them, or at
   * {@code reading} if that is later. Null if no version integrates an act, or if no version is
   * before it.
   *
   * @param occurrence the eId of the provision in the text
   */
  private static @Nullable String compare(
      ProvisionOnADay provision, String occurrence, InTheLanguage versions) {
    var reading = provision.reading();
    var act = provision.overTime().act();
    var language = provision.overTime().language();
    var eli = Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
    var integrating = provision.integrating();
    if (integrating.isEmpty()) {
      return null;
    }
    var from = versions.versions().flatMap(each -> each.predecessor(integrating.getFirst()));
    var last = integrating.getLast();
    var to = last.date().isAfter(reading.date()) ? last : reading;
    return from.filter(each -> each.date().isBefore(to.date()))
        .map(each ->
            new CompareAddress(Links.compare(eli, language), each.date(), to.date(), null, null)
                .href(occurrence))
        .orElse(null);
  }

  /**
   * One change of the provision.
   *
   * @param act the act, as cited
   * @param href the address of the page of the act. Null if the act has no page.
   * @param words what the act did. For example, "replaced it." or "replaced Article 6."
   * @param statement the state of the change on the day, with the date and the clause. Null where
   *     the change applies and the data gives no day for it.
   * @param tone "warn" where the change does not apply on the day, "open" where the data does not
   *     tell, "off" where the act is not in force yet. Null where the change applies.
   * @param change the address of the change on the page of its act. Null if the data does not give
   *     the change.
   */
  public record Line(
      String act,
      @Nullable String href,
      Message words,
      @Nullable Message statement,
      @Nullable String tone,
      @Nullable String change) {}
}
