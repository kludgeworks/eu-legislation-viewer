// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparedTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Ends;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.DifferVersion;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalImages;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalRenderer;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalTextApi;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Release;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What the fragments of the compare page share: the ends of a comparison from its canonical
 * address, its two built texts, their entity tag, the images of the comparison, and the rendering
 * of an element of the legal text. {@link ComparisonViewsController} and {@link
 * DifferenceController} use it.
 */
final class Fragments {
  private final ComparedTexts compared;
  private final Release release;
  private final LegalRenderer html;
  private final LegalImages legalImages;

  Fragments(ComparedTexts compared, Release release, LegalRenderer html, LegalImages legalImages) {
    this.compared = compared;
    this.release = release;
    this.html = html;
    this.legalImages = legalImages;
  }

  /** Returns the ends of the comparison at a canonical address of the compare page. */
  Ends ends(ActAddress address, LocalDate from, LocalDate to, @Nullable String only) {
    return compared
        .ends(address.eli(), address.language(), from, to, only)
        .orElseThrow(Requests::notFound);
  }

  /**
   * Returns the two texts of a fragment of the page of an amending act, or of a comparison, once
   * both are built ({@link Ends#texts}). Throws 404 if either text is not built.
   */
  static Ends.Built ready(Ends ends) {
    if (ends.texts() instanceof Ends.Built built) {
      return built;
    }
    throw Requests.notFound();
  }

  /**
   * Returns whether the browser has the fragment for {@code texts} already. Then the answer is "not
   * modified", with no body.
   */
  boolean notModified(HttpServletRequest request, HttpServletResponse response, Ends.Built texts) {
    return Release.notModified(
        request,
        response,
        Release.REVALIDATED,
        release.etag(texts.before(), texts.after(), DifferVersion.value()));
  }

  /** Returns a renderer bound to the two ends of {@code ends}, or {@link #html} if not built. */
  LegalRenderer renderer(Ends ends) {
    return ends.texts() instanceof Ends.Built built ? renderer(built) : html;
  }

  /** Returns a renderer bound to {@code texts} so deleted and current images resolve. */
  LegalRenderer renderer(Ends.Built texts) {
    return html.forComparison(texts.before(), texts.after());
  }

  /** Returns the images of the comparison of {@code texts}: deleted parts from the earlier text. */
  ImageBindings images(Ends.Built texts) {
    return legalImages.of(texts.before(), texts.after());
  }

  /** Returns the images of the comparison of {@code ends}, or none if its texts are not built. */
  ImageBindings images(Ends ends) {
    return ends.texts() instanceof Ends.Built built ? images(built) : LegalImages.none();
  }

  /** Returns {@code element} rendered as the legal text renders it. */
  String render(Element element, Ends.Built texts, boolean deleted) {
    return LegalTextApi.legalHtml(List.of(element), images(texts), deleted);
  }
}
