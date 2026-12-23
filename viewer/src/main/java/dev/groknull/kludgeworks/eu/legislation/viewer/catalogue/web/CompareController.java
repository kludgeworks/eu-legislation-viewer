// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedLaw;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedLaws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NoSuchAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NotCatalogued;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline.TwoDays;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ComparePage;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.InTheLanguage;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.Links;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

/**
 * Shows the Compare page of an act: the law on two days, in a language.
 *
 * <p>For example, {@code /eli/reg_impl/2015/1998/eng/compare?from=2016-02-29&amp;to=2017-06-03}.
 * Each end can be any day. The page shows the two days as the reader gave them.
 *
 * <p>With {@code occurrence}, the page is limited to one provision: the wording of the provision on
 * each of the two days, and the steps between them. The history of a provision on Read links there.
 *
 * <p>{@link ComparedLaws} tells which of its cases the page is in, and {@link ComparePage} puts the
 * case into the parts of the page. This controller decides nothing about the law.
 *
 * <p>The page is the catalogue's: the head of the act, the two days, the amending acts between
 * them, and the states of its preparation. What the comparison found is the comparison module's.
 * The page has a slot for it, which htmx fills from an address of that module ({@link
 * CompareAddress#differences}, or {@link CompareAddress#sides} for one provision) once both texts
 * are built. The page passes {@code view} on as the reader gave it. It does not know the views.
 *
 * <p>The act is prepared whole in the language before the page shows differences. Until then, the
 * page is the preparing page, which becomes this page in place.
 */
/*
 * A handler takes the act and the language of its address as an ActAddress, which
 * ActAddressResolver gives. The check knows only the arguments that Spring gives.
 */
@SuppressWarnings("RequestMappingAnnotation")
@Controller
class CompareController {
  private final ComparedLaws compared;
  private final TheVersions versions;
  private final DatesOfAnAct dates;
  private final Citations citations;

  CompareController(
      ComparedLaws compared, TheVersions versions, DatesOfAnAct dates, Citations citations) {
    this.compared = compared;
    this.versions = versions;
    this.dates = dates;
    this.citations = citations;
  }

  /**
   * Returns the compare page for the two days as given. Both days are required, with From no later
   * than To.
   *
   * <p>While the act is being prepared in the language, it returns the preparing page. When the act
   * is prepared, that page requests this address again with {@code prepared}. The page's content
   * then fades in.
   */
  @GetMapping(path = CompareAddress.PATH, produces = MediaType.TEXT_HTML_VALUE)
  ResponseEntity<ComposeHtml> page(
      ActAddress act, @Valid @ModelAttribute CompareRequest page, Frame frame) {
    var days = requireDays(page);
    var compared =
        this.compared
            .of(act.eli(), act.language(), days.from(), days.to(), page.occurrence())
            .orElseThrow(Requests::notFound);
    var of = compared.overTime().act();
    var more = new ArrayList<>(compared.overTime().references().keySet());
    if (compared instanceof ComparedLaw.Prepared ready) {
      more.addAll(ready.compared().acts());
      var provision = ready.compared().provision();
      if (provision != null) {
        more.addAll(provision.named());
      }
    }
    var cited = citations.of(of, act.language(), more);
    var timeline = of.timeline();
    var inTheLanguage = versions.in(timeline, act.language());
    return ResponseEntity.ok()
        .contentType(Requests.HTML)
        .body(
            CompareViews.compare(
                frame,
                ComparePage.of(
                    compared,
                    act.eli(),
                    act.language(),
                    page.occurrence(),
                    page.view(),
                    Boolean.TRUE.equals(page.prepared()),
                    frame,
                    new InTheLanguage(
                        inTheLanguage.orElse(null),
                        inTheLanguage
                            .flatMap(each -> versions.applicableOn(each, compared.today()))
                            .orElse(null),
                        inTheLanguage
                            .flatMap(each -> versions.nextAfter(each, compared.today()))
                            .orElse(null)),
                    versions.languagesOn(timeline, days.from()),
                    versions.languagesOn(timeline, days.to()),
                    PageDates.of(dates, of, null, days.from()),
                    cited::cite,
                    cited::plain)));
  }

  /**
   * Tries again to build the texts of the act, when the failure panel posts Try again to the
   * compare page. It tries again only the texts that failed where a new try may help. Then it
   * redirects to the page, which prepares the act again.
   */
  @PostMapping(path = CompareAddress.PATH)
  ResponseEntity<Void> retry(ActAddress act, @Valid @ModelAttribute CompareRequest page) {
    var requested = requireDays(page);
    var eli = act.eli();
    var language = act.language();
    var days =
        compared
            .retry(eli, language, requested.from(), requested.to())
            .orElseThrow(Requests::notFound);
    return ResponseEntity.status(HttpStatus.SEE_OTHER)
        .location(
            URI.create(
                new CompareAddress(Links.compare(eli, language), days.from(), days.to(), null, null)
                    .href()))
        .build();
  }

  private static TwoDays requireDays(CompareRequest page) {
    var from = page.from();
    var to = page.to();
    if (from == null || to == null || from.isAfter(to)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "A comparison needs from and to in order.");
    }
    return new TwoDays(from, to);
  }

  /**
   * What the address of a compare page asks for, beside the act and the language.
   *
   * @param from the earlier day, or null
   * @param to the later day, or null
   * @param view the comparison module's view, as the reader gave it, or null
   * @param occurrence the eId of the provision that the page is limited to, or null
   * @param prepared true if the preparing page asks again, now that the act is prepared, or null
   */
  record CompareRequest(
      @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate from,
      @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate to,
      @Nullable String view,
      @Nullable String occurrence,
      @Nullable Boolean prepared) {}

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
}
