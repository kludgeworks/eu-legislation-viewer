// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CitedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.FirstPage;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NoSuchAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NotCatalogued;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Reading;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Readings;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Today;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.InTheLanguage;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.Links;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ProvisionView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ReadPage;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import org.jspecify.annotations.Nullable;
import org.springframework.experimental.compose.servlet.ComposeHtml;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Shows the page of a version of an act, in a language.
 *
 * <p>The address has the ELI of the act, a date, and the EU code of the language, as an ELI has
 * them. For example, {@code /eli/reg_impl/2015/1998/2026-03-22/eng}. The date can be any date. The
 * page shows the version that applies on that date.
 *
 * <p>The act is prepared whole in the language, with every version, before the page shows a text.
 * Until then, the page is the preparing page, which becomes this page in place. Then the text of
 * the version loads from the content module, with its outline beside it. If the text could not be
 * built, the page shows why in its place. Where a new try may help, Try again posts to the page.
 *
 * <p>Versions that appeared after the act was prepared are prepared separately. The page does not
 * wait for them, but it says that they are being prepared.
 *
 * <p>The address of the act without a date redirects to the history of the act, if it has amending
 * acts. If not, or if the address has a date in {@code on}, it redirects to the page for today or
 * for that date. The address keeps the day asked: it is never moved to the first day of a version.
 *
 * <p>A day before the act's first version shows a panel that says the act didn't exist yet, or
 * wasn't in force yet.
 */
/*
 * A handler takes the act and the language of its address as an ActAddress, which
 * ActAddressResolver gives. The check knows only the arguments that Spring gives.
 */
@SuppressWarnings("RequestMappingAnnotation")
@Controller
class VersionController {
  private static final String PATH =
      "/eli/{type}/{year}/{number}/{date:\\d{4}-\\d{2}-\\d{2}}/{language}";

  private final Readings readings;
  private final Today today;
  private final TheVersions versions;
  private final DatesOfAnAct dates;
  private final Citations citations;

  VersionController(
      Readings readings,
      Today today,
      TheVersions versions,
      DatesOfAnAct dates,
      Citations citations) {
    this.readings = readings;
    this.today = today;
    this.versions = versions;
    this.dates = dates;
    this.citations = citations;
  }

  /**
   * Redirects to the first page of an act, in a language. An act that has amending acts opens on
   * its history. An act that no act changed opens on the law on today. If {@code on} is given, it
   * redirects to the law on that date. The date form of the Reading card sends {@code on}.
   */
  @GetMapping(path = "/eli/{type}/{year}/{number}/{language}", produces = MediaType.TEXT_HTML_VALUE)
  ResponseEntity<Void> act(ActAddress act, @Valid @ModelAttribute ActRequest asked) {
    var language = act.language();
    var eli = act.eli();
    return ActLookupPages.seeOther(
        switch (readings.first(eli, language, asked.on())) {
          case FirstPage.History _ -> Links.history(eli, null, language);
          case FirstPage.Read read -> Links.read(eli, read.day(), language);
        });
  }

  /**
   * Returns the page of the version.
   *
   * <p>While the act is being prepared in the language, it returns the preparing page. When the act
   * is prepared, that page requests this address again with {@code prepared}. The page's content
   * then fades in.
   */
  @GetMapping(path = PATH, produces = MediaType.TEXT_HTML_VALUE)
  ResponseEntity<ComposeHtml> page(
      ActAddress act, @Valid @ModelAttribute DayRequest day, Frame frame) {
    var reading =
        readings.of(act.eli(), act.language(), day.date()).orElseThrow(Requests::notFound);
    var of = reading.overTime().act();
    var cited = cited(reading);
    var page =
        ReadPage.of(
            reading,
            day.date(),
            Boolean.TRUE.equals(day.prepared()),
            frame.results(),
            inTheLanguage(of, act.language(), reading.today()),
            PageDates.of(dates, of, reading.version(), day.date()),
            cited::cite,
            cited::plain);
    return ResponseEntity.ok().contentType(Requests.HTML).body(ReadViews.read(frame, page));
  }

  /**
   * Returns the history of one provision of the text of the version: the acts that changed it, with
   * the state of each change on the date. The rest of the path names the provision ({@link
   * ProvisionId#path}). The Read page loads it under the provision. For example:
   *
   * <ul>
   *   <li>{@code /eli/reg/2008/767/2026-11-17/eng/provision/art_6/par_2}: Article 6(2).
   *   <li>{@code /eli/reg_impl/2018/2019/2025-06-23/eng/provision/deleted/art_2}: the deleted
   *       Article 2 that the text keeps.
   *   <li>{@code /eli/dir/2013/36/2026-01-11/eng/provision/title}: the title of the act.
   * </ul>
   */
  @GetMapping(path = PATH + "/provision/{*provision}", produces = MediaType.TEXT_HTML_VALUE)
  @ResponseBody
  String provision(
      ActAddress act,
      @Valid @ModelAttribute ProvisionRequest asked,
      @PathVariable("provision") String path,
      Frame frame) {
    return readings
        .provision(act.eli(), act.language(), asked.date(), ProvisionId.ofPath(path.substring(1)))
        .map(provision -> {
          var of = provision.overTime().act();
          var thisDay = today.today();
          var more = new ArrayList<>(provision.named());
          more.addAll(provision.overTime().references().keySet());
          var cited = citations.of(of, act.language(), more);
          return ReadViews.provision(
              frame.words(),
              ProvisionView.of(
                  provision,
                  thisDay,
                  inTheLanguage(of, act.language(), thisDay),
                  cited::cite,
                  cited::plain));
        })
        .orElseThrow(Requests::notFound);
  }

  /**
   * Tries again to build the texts of the act, when the failure panel posts Try again to the
   * version page. It tries again only the texts that failed where a new try may help. Then it
   * redirects to the page, which prepares the act again.
   */
  @PostMapping(path = PATH)
  ResponseEntity<Void> retry(ActAddress act, @Valid @ModelAttribute DayRequest day) {
    readings.retry(act.eli(), act.language());
    return ResponseEntity.status(HttpStatus.SEE_OTHER)
        .location(URI.create(Links.read(act.eli(), day.date(), act.language())))
        .build();
  }

  /**
   * What the address of the first page of an act asks for, beside the act and the language.
   *
   * @param on the day that the date form of the Reading card sends, or null
   */
  record ActRequest(@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate on) {}

  /**
   * What the address of the page of the law on a day asks for, beside the act and the language.
   *
   * @param date the day, from the path
   * @param prepared true if the preparing page asks again, now that the act is prepared, or null
   */
  record DayRequest(
      @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
      @Nullable Boolean prepared) {}

  /**
   * What the address of the history of one provision asks for, beside the act, the language and the
   * provision.
   *
   * @param date the day of the text, from the path
   */
  record ProvisionRequest(@NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {}

  /** Answers a page whose act the catalogue does not have yet with the page that waits for it. */
  @ExceptionHandler(NotCatalogued.class)
  ResponseEntity<ComposeHtml> notCatalogued(NotCatalogued notCatalogued, Frame frame) {
    return ActLookupPages.lookingUp(notCatalogued, frame);
  }

  /** Answers a page whose address no act has with the page that says so, with 404. */
  @ExceptionHandler(NoSuchAct.class)
  ResponseEntity<ComposeHtml> missing(NoSuchAct missing, Frame frame) {
    return ActLookupPages.missing(missing, frame);
  }

  /**
   * Returns how the page of {@code reading} cites the acts that it names: also the acts that the
   * text of the version names, and the acts of the history of the act.
   */
  private CitedActs cited(Reading reading) {
    var overTime = reading.overTime();
    var more = new ArrayList<>(overTime.references().keySet());
    if (reading instanceof Reading.Prepared ready) {
      more.addAll(ready.named());
      var text = ready.text();
      if (text != null) {
        more.addAll(text.named());
      }
    }
    return citations.of(overTime.act(), overTime.language(), more);
  }

  /**
   * Returns the versions of {@code act} in {@code language}, the one that applies on {@code
   * thisDay}, and the next.
   */
  private InTheLanguage inTheLanguage(Act act, Language language, LocalDate thisDay) {
    var timeline = versions.in(act, language);
    return new InTheLanguage(
        timeline.orElse(null),
        timeline.flatMap(each -> versions.applicableOn(each, thisDay)).orElse(null),
        timeline.flatMap(each -> versions.nextAfter(each, thisDay)).orElse(null));
  }
}
