// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Lookups;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Typed;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FindView;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.CellarFailures;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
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
 * gets the act after its last amending act ({@link Typed#read}).
 *
 * <ul>
 *   <li>One act: 303 to {@link ActAddress#last}. An act with no ELI has no page: the answer gives
 *       its title and its address on EUR-Lex.
 *   <li>A number of two acts or more ({@link Searches#numbered}): the list of these acts only.
 *   <li>Other words: the acts whose title matches them, 20 on a page ({@link Searches#matching}). A
 *       page that is no number, or below 1, is page 1. A page after the last one: 404.
 *   <li>No act: 404.
 *   <li>The CELEX number of a document that the viewer does not cover ({@link
 *       ActIdentifier#covered}): 404, with its address on EUR-Lex. The Publications Office is not
 *       asked.
 *   <li>No answer of the Publications Office in {@link FindProperties#timeLimit}: 503. A lookup
 *       that fails for a different reason: 502.
 * </ul>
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

  /** The language of the page that Find goes to. The page has links to the other languages. */
  private static final Language LANGUAGE = Language.ENG;

  private static final String PATH = "/";

  /** A page number that can be a page: 1 to 9 digits. A longer number is after the last page. */
  private static final Pattern PAGE = Pattern.compile("\\d{1,9}");

  private static final Pattern DIGITS = Pattern.compile("\\d+");

  /** The highest page whose first match the search can count to. */
  private static final int LAST_PAGE = Integer.MAX_VALUE / PAGE_SIZE;

  private final Lookups lookups;
  private final Searches searches;
  private final Citations citations;
  private final Duration timeLimit;

  FindController(
      Lookups lookups, Searches searches, Citations citations, FindProperties properties) {
    this.lookups = lookups;
    this.searches = searches;
    this.citations = citations;
    this.timeLimit = properties.timeLimit();
  }

  /** Returns the page Find with the empty field. */
  @GetMapping(path = PATH, params = "!q", produces = MediaType.TEXT_HTML_VALUE)
  ResponseEntity<ComposeHtml> page(Frame frame) {
    return respond(frame, HttpStatus.OK, FindView.empty());
  }

  /**
   * Answers what the reader typed, {@code q}, on the page {@code page} of the matches. A value of
   * {@code q} with spaces only gives the page with the empty field.
   */
  @GetMapping(path = PATH, params = "q", produces = MediaType.TEXT_HTML_VALUE)
  CompletableFuture<ResponseEntity<ComposeHtml>> find(
      Frame frame, @RequestParam String q, @RequestParam(defaultValue = "1") String page) {
    var started = System.nanoTime();
    var typed = Typed.read(q);
    if (typed.isEmpty()) {
      return CompletableFuture.completedFuture(page(frame));
    }
    var answer =
        switch (typed.orElseThrow()) {
          case Typed.ByEli(var eli) -> act(frame, q, lookups.lookUp(eli));
          case Typed.ByCelex(var act) ->
              act.covered()
                  ? act(frame, q, lookups.lookUp(act))
                  : CompletableFuture.completedFuture(notCovered(frame, q, act));
          case Typed.ByConsolidatedText(var celex) -> act(frame, q, lookups.lookUpByVersion(celex));
          case Typed.Words(var words) -> words(frame, q, words, pageNumber(page));
        };
    return answer.whenComplete((response, failure) ->
        LOG.info(
            "Find by {}: {}, in {} ms",
            typed.orElseThrow().getClass().getSimpleName(),
            response == null ? "failed" : response.getStatusCode(),
            Duration.ofNanos(System.nanoTime() - started).toMillis()));
  }

  private static int pageNumber(String page) {
    var digits = page.strip();
    if (PAGE.matcher(digits).matches()) {
      return Math.max(Integer.parseInt(digits), 1);
    }
    return DIGITS.matcher(digits).matches() ? Integer.MAX_VALUE : 1;
  }

  /**
   * Answers words: the acts that a number names, else the acts whose title matches them, on {@code
   * page}.
   */
  private CompletableFuture<ResponseEntity<ComposeHtml>> words(
      Frame frame, String q, String words, int page) {
    var numbered = searches.numbered(words);
    if (numbered.isPresent()) {
      var acts = numbered.orElseThrow();
      if (acts.isEmpty()) {
        return CompletableFuture.completedFuture(notFound(frame, q));
      }
      if (page > 1) {
        return CompletableFuture.completedFuture(noSuchPage(frame, q));
      }
      if (acts.size() == 1) {
        return act(frame, q, lookups.lookUp(acts.getFirst().id()));
      }
      return CompletableFuture.completedFuture(matches(frame, q, acts, null));
    }
    if (page > LAST_PAGE) {
      return CompletableFuture.completedFuture(noSuchPage(frame, q));
    }
    var query = Searches.Query.of(words, Searches.Kind.ALL, (page - 1) * PAGE_SIZE, PAGE_SIZE);
    if (query.isEmpty()) {
      return CompletableFuture.completedFuture(notFound(frame, q));
    }
    var found = searches.matching(query.orElseThrow());
    if (found.acts().isEmpty()) {
      return CompletableFuture.completedFuture(
          page > 1 ? noSuchPage(frame, q) : notFound(frame, q));
    }
    return CompletableFuture.completedFuture(
        matches(frame, q, found.acts(), found.more() ? address(q, page + 1) : null));
  }

  private ResponseEntity<ComposeHtml> matches(
      Frame frame, String q, List<Searches.Match> acts, @Nullable String next) {
    var entries =
        acts.stream()
            .map(match ->
                FindView.entry(
                    match, citations.number(match.id(), match.title()).orElse(null), LANGUAGE))
            .toList();
    return respond(frame, HttpStatus.OK, new FindView(q, new FindView.Matches(entries, next)));
  }

  /**
   * Answers the lookup of one act, when it ends or after {@link #timeLimit}. A lookup that does not
   * end in time continues in the background.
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
            if (cause instanceof TimeoutException) {
              return respond(
                  frame,
                  HttpStatus.SERVICE_UNAVAILABLE,
                  new FindView(q, new FindView.NotAnswered()));
            }
            // The lookup logs the failure.
            return respond(
                frame,
                HttpStatus.BAD_GATEWAY,
                new FindView(q, new FindView.Failed(CellarFailures.unavailable(failure))));
          }
          return act.map(found -> found(frame, q, found)).orElseGet(() -> notFound(frame, q));
        });
  }

  private ResponseEntity<ComposeHtml> found(Frame frame, String q, Act act) {
    var eli = act.eli();
    if (eli == null) {
      var entry = FindView.entry(act, citations.number(act, act.id()).orElse(null), LANGUAGE);
      return respond(frame, HttpStatus.OK, new FindView(q, new FindView.NoPage(entry)));
    }
    return ResponseEntity.status(HttpStatus.SEE_OTHER)
        .location(URI.create(ActAddress.last(eli, LANGUAGE).href()))
        .build();
  }

  private static ResponseEntity<ComposeHtml> notCovered(Frame frame, String q, ActIdentifier act) {
    return respond(
        frame,
        HttpStatus.NOT_FOUND,
        new FindView(q, new FindView.NotCovered(act.eurLex(LANGUAGE))));
  }

  private static ResponseEntity<ComposeHtml> noSuchPage(Frame frame, String q) {
    return respond(
        frame, HttpStatus.NOT_FOUND, new FindView(q, new FindView.NoSuchPage(address(q, 1))));
  }

  private static ResponseEntity<ComposeHtml> notFound(Frame frame, String q) {
    return respond(frame, HttpStatus.NOT_FOUND, new FindView(q, new FindView.NotFound()));
  }

  private static ResponseEntity<ComposeHtml> respond(
      Frame frame, HttpStatus status, FindView view) {
    return ResponseEntity.status(status)
        .contentType(Requests.HTML)
        .body(FindViews.find(frame, view));
  }

  /** Returns the address of the page {@code page} of the matches of {@code q}. Page 1 has none. */
  private static String address(String q, int page) {
    var address = UriComponentsBuilder.fromPath(PATH).queryParam("q", "{q}");
    if (page > 1) {
      address.queryParam("page", page);
    }
    return address.encode().buildAndExpand(q).toUriString();
  }
}
