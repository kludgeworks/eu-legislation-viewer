// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NamedAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NamedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HomePage;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.Links;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.OpenStreams;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.experimental.compose.servlet.ComposeHtml;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * The home page. It has one box, Find an act.
 *
 * <ul>
 *   <li>A CELEX number or ELI opens the act. The local index can also identify an act by an
 *       unambiguous citation.
 *   <li>Other words list matching acts, one page at a time. A filter limits results to a kind of
 *       act, for example {@code ?type=regulation}.
 * </ul>
 *
 * <p>Each search is logged once at INFO.
 *
 * <p>The search is kept in the {@link Frame#SEARCH} cookie for a while. The site bar uses it to
 * link back to the results.
 */
/*
 * A handler takes the frame of its page as a Frame, which the site module gives. The check knows
 * only the arguments that Spring gives.
 */
@SuppressWarnings("RequestMappingAnnotation")
@Controller
class HomeController {
  private static final Logger LOG = LoggerFactory.getLogger(HomeController.class);

  /** The address that looks up an act the catalogue does not have yet. */
  static final String LOOK_UP = "/lookup";

  /** The address of the stream that says when a lookup ends. */
  static final String LOOK_UP_EVENTS = LOOK_UP + "/events";

  /** How long a lookup's stream lasts before the page is asked to connect again. */
  private static final Duration STREAM = Duration.ofMinutes(2);

  /** How many acts a page of results has. */
  static final int PAGE = 20;

  /** How long the way back to a search's results stays in the site bar. */
  private static final Duration REMEMBERED = Duration.ofHours(2);

  private final NamedActs named;
  private final Searches search;
  private final OpenStreams open;
  private final Citations citations;

  HomeController(NamedActs named, Searches search, OpenStreams open, Citations citations) {
    this.named = named;
    this.search = search;
    this.open = open;
    this.citations = citations;
  }

  /**
   * Returns the home page. With {@code q}, it redirects to the act, or it returns the results of
   * the kind {@code type}, at the page {@code page}. Returns 404 for a kind or a page that does not
   * exist.
   */
  @GetMapping(path = "/", produces = MediaType.TEXT_HTML_VALUE)
  ResponseEntity<ComposeHtml> home(
      @RequestParam(defaultValue = "") String q,
      @RequestParam(defaultValue = "all") String type,
      @RequestParam(defaultValue = "1") int page,
      Frame frame) {
    var kind = Searches.Kind.of(type).orElseThrow(Requests::notFound);
    if (page < 1) {
      throw Requests.notFound();
    }
    var words = q.strip();
    if (words.isEmpty()) {
      return page(frame, HomePage.empty());
    }
    var started = System.nanoTime();
    var act = named.searched(words, kind);
    if (act.isPresent()) {
      return show(act.orElseThrow(), words, frame);
    }
    var query = Searches.Query.of(words, kind, (page - 1) * PAGE, PAGE);
    if (query.isEmpty()) {
      LOG.info("Searched for “{}”: no words to search by", typed(words));
      return page(frame, HomePage.noWords(words));
    }
    var found = search.matching(query.orElseThrow());
    LOG.info(
        "Searched for “{}” by title words {} ({}, page {}): {} acts{}, in {} ms",
        typed(words),
        query.orElseThrow().words(),
        kind.code(),
        page,
        found.acts().size(),
        found.more() ? " and more" : "",
        millis(started));
    var remembered =
        ResponseCookie.from(
                Frame.SEARCH,
                "q="
                    + URLEncoder.encode(words, StandardCharsets.UTF_8)
                    + (kind == Searches.Kind.ALL ? "" : "&type=" + kind.code()))
            .path("/")
            .maxAge(REMEMBERED)
            .httpOnly(true)
            .sameSite("Lax")
            .build();
    var numbers = new HashMap<ActIdentifier, Optional<String>>();
    found.acts().stream()
        .flatMap(match -> match.amends().stream())
        .forEach(amended -> numbers.put(amended.id(), citations.number(amended.id(), "")));
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, remembered.toString())
        .contentType(Requests.HTML)
        .body(
            HomeViews.home(
                frame,
                HomePage.found(
                    words,
                    kind,
                    page,
                    PAGE,
                    found,
                    each -> numbers.getOrDefault(each, Optional.empty()))));
  }

  /**
   * Looks up the act that {@code q}, a CELEX number or an ELI, names, and goes to it. The home page
   * asks for this address when the lookup of the act found it, and a page without JavaScript goes
   * to it at once: it waits for the lookup, which runs in the background ({@link NamedActs}). If no
   * act has it, the response is the home page that says so. If the Publications Office does not
   * answer, the response is the home page that says so, with 503. Other words go to their results.
   * A lookup is logged when it starts and when it ends.
   */
  @GetMapping(path = LOOK_UP, produces = MediaType.TEXT_HTML_VALUE)
  ResponseEntity<ComposeHtml> lookUp(@RequestParam String q, Frame frame) {
    var words = q.strip();
    return named
        .lookedUp(words)
        .map(act -> show(act, words, frame))
        .orElseGet(() ->
            ResponseEntity.status(HttpStatus.SEE_OTHER)
                .location(URI.create(Links.home(words, Searches.Kind.ALL, 1)))
                .build());
  }

  /**
   * Returns the stream of the lookup of the act that {@code q}, a CELEX number or an ELI, names.
   * The home page waits on it while it looks the act up. The stream joins the lookup that runs, or
   * starts one.
   *
   * <ul>
   *   <li>If the lookup found the act, it sends the event {@code done}, and the page asks the
   *       lookup address, which goes to the act.
   *   <li>Else it sends the fragment of the page that says that no act has it, or that the
   *       Publications Office did not answer.
   * </ul>
   *
   * <p>Returns 404 for words that name no act.
   */
  @GetMapping(path = LOOK_UP_EVENTS, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  SseEmitter lookUpEvents(@RequestParam String q, Frame frame) {
    var words = q.strip();
    var running = named.lookingUp(words).orElseThrow(Requests::notFound);
    var unanswered = HomePage.unanswered(words, running.name());
    var emitter = open.open(STREAM);
    running
        .found()
        .handle((found, failure) -> {
          try {
            if (failure == null && found) {
              emitter.send(SseEmitter.event().name("done").data(""));
            } else {
              var none = failure == null ? HomePage.noActLine(words) : null;
              var ended = HomeViews.lookupEnded(frame.words(), unanswered, none);
              emitter.send(SseEmitter.event().data(ended));
            }
            open.end(emitter);
          } catch (IOException | IllegalStateException e) {
            // The page went away, so its stream is no longer necessary.
            LOG.debug("A lookup's stream closed: {}", e.toString());
          }
          return null;
        })
        .exceptionally(e -> {
          LOG.warn("A lookup's stream failed", e);
          return null;
        });
    return emitter;
  }

  /**
   * Returns the answer for words that name one act:
   *
   * <ul>
   *   <li>a redirect to the act, if the catalogue has it
   *   <li>the home page that says that no act has the number
   *   <li>the home page that says it looks the act up, and waits for the lookup
   *   <li>the home page that says that the Publications Office did not answer, with 503
   * </ul>
   */
  private ResponseEntity<ComposeHtml> show(NamedAct act, String words, Frame frame) {
    var name = act.name();
    return switch (act) {
      case NamedAct.Found found ->
          ResponseEntity.status(HttpStatus.SEE_OTHER)
              .location(URI.create(Links.act(found.eli(), Language.ENG)))
              .build();
      case NamedAct.NoAct _ -> page(frame, HomePage.noAct(words));
      case NamedAct.LookingUp _ ->
          page(
              frame,
              HomePage.lookingUp(
                  words,
                  name,
                  LOOK_UP + "?q=" + URLEncoder.encode(words, StandardCharsets.UTF_8),
                  LOOK_UP_EVENTS + "?q=" + URLEncoder.encode(words, StandardCharsets.UTF_8)));
      case NamedAct.Unanswered _ ->
          ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
              .contentType(Requests.HTML)
              .body(HomeViews.home(frame, HomePage.noAnswer(words, name)));
    };
  }

  /**
   * Returns what the reader typed, on one line. Thus a line break in it cannot start a log line of
   * its own.
   */
  private static String typed(String words) {
    return words.replaceAll("[\\r\\n]+", " ");
  }

  private static long millis(long started) {
    return Duration.ofNanos(System.nanoTime() - started).toMillis();
  }

  private ResponseEntity<ComposeHtml> page(Frame frame, HomePage home) {
    return ResponseEntity.ok().contentType(Requests.HTML).body(HomeViews.home(frame, home));
  }
}
