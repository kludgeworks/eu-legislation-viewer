// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedLaw;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedLaws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NoSuchAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NotCatalogued;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline.TwoDays;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ComparePage;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.Links;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import gg.jte.generated.precompiled.Templates;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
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
 * <p>The page redirects to the canonical address of the comparison in these cases:
 *
 * <ul>
 *   <li>From is after To.
 *   <li>A day is missing.
 * </ul>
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
  private final Templates templates;

  CompareController(ComparedLaws compared, Templates templates) {
    this.compared = compared;
    this.templates = templates;
  }

  /**
   * Returns the compare page, or redirects to the canonical address of the comparison. That address
   * has both days, From before To. The days are kept as asked.
   *
   * <p>While the act is being prepared in the language, it returns the preparing page. When the act
   * is prepared, that page requests this address again with {@code prepared}. The page's content
   * then fades in.
   */
  @GetMapping(path = CompareAddress.PATH, produces = MediaType.TEXT_HTML_VALUE)
  ResponseEntity<String> page(
      ActAddress act, @Valid @ModelAttribute CompareRequest page, Frame frame) {
    var compared =
        this.compared
            .of(act.eli(), act.language(), page.from(), page.to(), page.occurrence())
            .orElseThrow(Requests::notFound);
    if (compared instanceof ComparedLaw.Elsewhere elsewhere) {
      return ActLookupPages.seeOther(address(act, page, elsewhere.days()));
    }
    return ResponseEntity.ok()
        .contentType(Requests.HTML)
        .body(
            templates
                .catalogueCompare(
                    frame,
                    ComparePage.of(
                        compared,
                        act.eli(),
                        act.language(),
                        page.occurrence(),
                        page.view(),
                        Boolean.TRUE.equals(page.prepared()),
                        frame))
                .render());
  }

  /**
   * Tries again to build the texts of the act, when the failure panel posts Try again to the
   * compare page. It tries again only the texts that failed where a new try may help. Then it
   * redirects to the page, which prepares the act again.
   */
  @PostMapping(path = CompareAddress.PATH)
  ResponseEntity<Void> retry(ActAddress act, @Valid @ModelAttribute CompareRequest page) {
    var eli = act.eli();
    var language = act.language();
    var from = page.from();
    var to = page.to();
    if (from == null || to == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A comparison needs from and to.");
    }
    var days = compared.retry(eli, language, from, to).orElseThrow(Requests::notFound);
    return ResponseEntity.status(HttpStatus.SEE_OTHER)
        .location(
            URI.create(
                new CompareAddress(Links.compare(eli, language), days.from(), days.to(), null, null)
                    .href()))
        .build();
  }

  /** Returns the address of the page at {@code days}, with its view or its provision. */
  private static String address(ActAddress act, CompareRequest page, TwoDays days) {
    var occurrence = page.occurrence();
    var at =
        new CompareAddress(
            Links.compare(act.eli(), act.language()), days.from(), days.to(), null, page.view());
    return occurrence == null ? at.href() : at.href(occurrence);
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
  ResponseEntity<String> notCatalogued(NotCatalogued notCatalogued, Frame frame) {
    return ActLookupPages.lookingUp(templates, notCatalogued, frame);
  }

  /** Answers a page whose address no act has with the page that says so, with 404. */
  @ExceptionHandler(NoSuchAct.class)
  ResponseEntity<String> missing(NoSuchAct missing, Frame frame) {
    return ActLookupPages.missing(templates, missing, frame);
  }
}
