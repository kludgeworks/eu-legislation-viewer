// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Lookups;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Typed;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FindView;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.experimental.compose.servlet.ComposeHtml;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * The page Find, at {@code /}: the reader gives a number, a CELEX number, an ELI or an address, and
 * gets the act after its last amending act. What the reader typed is read by {@link Typed#read}.
 *
 * <ul>
 *   <li>One act: 303 to the page of the act after its last amending act, {@link ActAddress#last}.
 *   <li>Words that name no one act ({@link Searches#identified}): the acts that match them, 20 on a
 *       page ({@link Searches#matching}).
 *   <li>No act: 404, the page with the field and the words that no act was found.
 *   <li>The Publications Office does not answer in time: 503, the page with the field and the words
 *       that it did not answer yet.
 *   <li>One act that has no ELI: the page with the words that the viewer has no page for the act
 *       yet, with its title and its address on EUR-Lex. The page of an act has an ELI in its
 *       address ({@link ActAddress}).
 * </ul>
 *
 * <p>An act that the catalogue does not have yet is looked up at the Publications Office ({@link
 * Lookups}). The answer waits for the lookup with the standard asynchronous return of Spring MVC,
 * at most {@link FindProperties#timeLimit}.
 */
/*
 * A handler takes the frame of its page as a Frame, which the site module gives. The check knows
 * only the arguments that Spring gives.
 */
@SuppressWarnings("RequestMappingAnnotation")
@Controller
@EnableConfigurationProperties(FindProperties.class)
class FindController {
  private static final Logger LOG = LoggerFactory.getLogger(FindController.class);

  /** The most acts that one page of matches has. */
  static final int PAGE_SIZE = 20;

  /** The language of the page of the act that Find goes to. The page has links to the others. */
  private static final Language LANGUAGE = Language.ENG;

  private static final String PATH = "/";

  private final Lookups lookups;
  private final Searches searches;
  private final Duration timeLimit;

  FindController(Lookups lookups, Searches searches, FindProperties properties) {
    this.lookups = lookups;
    this.searches = searches;
    this.timeLimit = properties.timeLimit();
  }

  /** Returns the page Find with the empty field. */
  @GetMapping(path = PATH, params = "!q", produces = MediaType.TEXT_HTML_VALUE)
  ResponseEntity<ComposeHtml> page(Frame frame) {
    return page(frame, HttpStatus.OK, FindView.empty());
  }

  /**
   * Answers what the reader typed, {@code q}. {@code page} is the page of the matches, from 1. A
   * value of {@code q} with spaces only gives the page with the empty field.
   */
  @GetMapping(path = PATH, params = "q", produces = MediaType.TEXT_HTML_VALUE)
  CompletableFuture<ResponseEntity<ComposeHtml>> find(
      Frame frame, @RequestParam String q, @RequestParam(defaultValue = "1") int page) {
    var started = System.nanoTime();
    var typed = Typed.read(q);
    if (typed.isEmpty()) {
      return CompletableFuture.completedFuture(page(frame));
    }
    var answer =
        switch (typed.get()) {
          case Typed.ByEli(var eli) -> act(frame, q, lookups.lookUp(eli));
          case Typed.ByCelex(var act) -> act(frame, q, lookups.lookUp(act));
          case Typed.ByConsolidatedText(var celex) -> act(frame, q, lookups.lookUpByVersion(celex));
          case Typed.Words(var words) -> words(frame, q, words, Math.max(page, 1));
        };
    return answer.whenComplete((response, failure) ->
        LOG.info(
            "Find {}: {}, in {} ms",
            typed.get().getClass().getSimpleName(),
            response == null ? "failed" : response.getStatusCode(),
            Duration.ofNanos(System.nanoTime() - started).toMillis()));
  }

  /** Answers words: the one act that they name, or the acts that match them. */
  private CompletableFuture<ResponseEntity<ComposeHtml>> words(
      Frame frame, String q, String words, int page) {
    var identified = searches.identified(words);
    if (identified.isPresent()) {
      return act(frame, q, lookups.lookUp(identified.get()));
    }
    var query = Searches.Query.of(words, Searches.Kind.ALL, (page - 1) * PAGE_SIZE, PAGE_SIZE);
    if (query.isEmpty()) {
      return CompletableFuture.completedFuture(notFound(frame, q));
    }
    var found = searches.matching(query.get());
    if (found.acts().isEmpty()) {
      return CompletableFuture.completedFuture(notFound(frame, q));
    }
    var matches =
        new FindView.Matches(
            found.acts().stream().map(match -> FindView.entry(match, LANGUAGE)).toList(),
            found.more() ? next(q, page) : null);
    return CompletableFuture.completedFuture(page(frame, HttpStatus.OK, new FindView(q, matches)));
  }

  /**
   * Answers the lookup of one act, when it ends or after {@link #timeLimit}. A lookup that does not
   * end in time goes on in the background.
   */
  private CompletableFuture<ResponseEntity<ComposeHtml>> act(
      Frame frame, String q, CompletableFuture<Optional<Act>> lookup) {
    return lookup
        .copy()
        .orTimeout(timeLimit.toMillis(), TimeUnit.MILLISECONDS)
        .handle((act, failure) -> {
          if (failure != null) {
            var cause =
                failure instanceof CompletionException wrapped ? wrapped.getCause() : failure;
            if (!(cause instanceof TimeoutException)) {
              LOG.debug("Find {}: the Publications Office did not answer", q, cause);
            }
            return page(
                frame, HttpStatus.SERVICE_UNAVAILABLE, new FindView(q, new FindView.NotAnswered()));
          }
          return act.map(found -> found(frame, q, found)).orElseGet(() -> notFound(frame, q));
        });
  }

  private static ResponseEntity<ComposeHtml> found(Frame frame, String q, Act act) {
    var eli = act.eli();
    if (eli == null) {
      return page(
          frame,
          HttpStatus.OK,
          new FindView(q, new FindView.NoPage(FindView.entry(act, LANGUAGE))));
    }
    return ResponseEntity.status(HttpStatus.SEE_OTHER)
        .location(URI.create(ActAddress.last(eli, LANGUAGE).href()))
        .build();
  }

  private static ResponseEntity<ComposeHtml> notFound(Frame frame, String q) {
    return page(frame, HttpStatus.NOT_FOUND, new FindView(q, new FindView.NotFound()));
  }

  private static ResponseEntity<ComposeHtml> page(Frame frame, HttpStatus status, FindView view) {
    return ResponseEntity.status(status)
        .contentType(Requests.HTML)
        .body(CatalogueViews.find(frame, view));
  }

  /** Returns the address of the page of matches after {@code page}. */
  private static String next(String q, int page) {
    return UriComponentsBuilder.fromPath(PATH)
        .queryParam("q", "{q}")
        .queryParam("page", "{page}")
        .encode()
        .buildAndExpand(q, page + 1)
        .toUriString();
  }
}
