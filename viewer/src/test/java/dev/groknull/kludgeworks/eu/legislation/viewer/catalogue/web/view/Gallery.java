// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jsoup.nodes.DataNode;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * The gallery of the components: one page that shows each fixture of each component, in English and
 * in the pseudo-language, in the light theme and in the dark theme. It needs no Spring and no
 * database: it writes the precompiled templates with the fixtures, and puts the stylesheets of the
 * viewer in the page.
 *
 * <p>{@code mise run ui:gallery} writes the page to {@code ui-gallery/index.html}.
 *
 * <p>The gallery is a tool for the redesign of the pages, to review the components while the pages
 * are built again. It is not a part of the viewer and it has no test. Delete it when the redesign
 * is done. The fixtures stay: the tests of the components use them.
 */
final class Gallery {
  /** The stylesheets of the viewer that the gallery needs, in the order of a page. */
  private static final List<String> STYLESHEETS =
      List.of(
          "site.css",
          "catalogue.css",
          "pages/history.css",
          "components/act-status.css",
          "components/amending-acts.css",
          "components/amending-status.css",
          "components/change-groups.css",
          "components/change-sequence.css",
          "components/corrigenda.css",
          "components/days-between.css",
          "components/day-control.css",
          "components/journal-link.css",
          "components/reading-card.css",
          "components/failure-panel.css",
          "components/period.css",
          "components/find-act.css",
          "components/looking.css",
          "components/search-results.css");

  private Gallery() {}

  /** Writes the gallery to {@code index.html} in the folder that the first argument names. */
  public static void main(String[] args) throws IOException {
    var folder = Path.of(args[0]);
    Files.createDirectories(folder);
    var file = folder.resolve("index.html");
    Files.writeString(
        file,
        page(
            Stream.of(
                    HistoryFixtures.all(),
                    AmendingFixtures.all(),
                    HomeFixtures.all(),
                    HandbookFixtures.all(),
                    ReadFixtures.all(),
                    CompareFixtures.all())
                .flatMap(List::stream)
                .toList()),
        StandardCharsets.UTF_8);
    System.out.println("The gallery is in " + file.toAbsolutePath());
  }

  /** The layout of the gallery itself: a grid of four renderings for each fixture. */
  private static final String LAYOUT =
      """
      .gallery { max-width: 90rem; margin: 0 auto; padding: 1rem 1.5rem 4rem; }
      .gallery .component { margin: 2.5rem 0 0; font: 600 1.125rem ui-monospace, monospace; }
      .gallery .fixture { margin: 1.5rem 0 0.5rem; font-size: 0.875rem; font-weight: 600; }
      .gallery .shown { display: grid; grid-template-columns: 1fr 1fr; gap: 1rem; }
      .gallery .in { padding: 1rem; border: 1px solid var(--line); background: var(--bg);
        color: var(--ink); }
      .gallery .in::before { content: attr(data-shows); display: block; margin: 0 0 0.75rem;
        color: var(--muted); font: 0.6875rem ui-monospace, monospace; }
      """;

  /** Returns the page of the gallery with {@code fixtures}. */
  static String page(List<Fixture> fixtures) {
    var english = Words.in(Locale.UK);
    var pseudo = Words.pseudo();
    var page = Document.createShell("");
    page.title("Gallery of the components");
    page.head().appendElement("meta").attr("charset", "utf-8");
    page.head()
        .appendElement("style")
        .appendChild(
            new DataNode(
                STYLESHEETS.stream().map(Gallery::stylesheet).collect(Collectors.joining("\n"))
                    + LAYOUT));
    var gallery = page.body().appendElement("main").addClass("gallery");
    gallery.appendElement("h1").text("Gallery of the components");
    String component = null;
    for (var fixture : fixtures) {
      if (!fixture.component().equals(component)) {
        component = fixture.component();
        gallery.appendElement("h2").addClass("component").text(component);
      }
      gallery.appendElement("h3").addClass("fixture").text(fixture.name());
      var shown = gallery.appendElement("div").addClass("shown");
      for (var scheme : List.of("light", "dark")) {
        shown(shown, fixture, english, "English", scheme);
        shown(shown, fixture, pseudo, "pseudo-language", scheme);
      }
    }
    return page.outerHtml();
  }

  /** Adds {@code fixture} to {@code shown}, as its component writes it with {@code words}. */
  private static void shown(
      Element shown, Fixture fixture, Words words, String language, String scheme) {
    shown
        .appendElement("div")
        .addClass("in")
        .attr("style", "color-scheme: " + scheme)
        .attr("lang", words.language())
        .attr("data-shows", language + ", " + scheme)
        .html(fixture.written(words));
  }

  private static String stylesheet(String name) {
    try (var in = Gallery.class.getResourceAsStream("/static/css/" + name)) {
      if (in == null) {
        throw new IllegalStateException("No stylesheet " + name);
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
