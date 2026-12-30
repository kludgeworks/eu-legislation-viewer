// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.broadcast.Broadcast;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Lookups;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NoSuchAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NotCatalogued;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PreparationChanged;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActText;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBinding;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalImages;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.EventStreams;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.OpenStreams;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.experimental.compose.servlet.ComposeHtml;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.util.ServletRequestPathUtils;
import org.springframework.web.util.UriUtils;

/**
 * The place The act: the text after one amending act, with the changes of that act in their
 * position, at the address of the act ({@link ActAddress}): {@code
 * /eli/{type}/{year}/{number}/{language}/after/{celex}}.
 *
 * <p>It finds the act by its ELI. If the catalogue does not have the act yet, it waits for the
 * Publications Office for at most {@link #WAIT}. It asks {@link ActPages} for the page and its
 * text, and gathers the images of the texts. It decides nothing about the law.
 *
 * <p>The same address also answers a page that waits for its texts. A request that accepts only
 * server-sent events gets the progress of the preparation, and a {@code POST} tries again the texts
 * that failed.
 */
@Controller
class ActController {
  private static final Logger LOG = LoggerFactory.getLogger(ActController.class);

  /** How long a page waits for the Publications Office to answer about an act. */
  static final Duration WAIT = Duration.ofSeconds(10);

  /** After how many seconds a reader can try again when the Publications Office did not answer. */
  private static final String RETRY_AFTER = "2";

  private static final Pattern DETAIL = Pattern.compile("^(.+?)/(changes|history)/(.*)$");

  private static final Pattern DAY = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

  /** How long the stream of a page that waits for its texts lasts. */
  private static final Duration LASTS = Duration.ofMinutes(10);

  /** The event that ends the stream of a page: its texts are no longer prepared. */
  static final String SETTLED = "settled";

  private final Lookups lookups;
  private final ActPages pages;
  private final LegalImages images;
  private final Texts texts;
  private final EventStreams<Waiting> streams;

  ActController(
      Lookups lookups, ActPages pages, LegalImages images, Texts texts, OpenStreams open) {
    this.lookups = lookups;
    this.pages = pages;
    this.images = images;
    this.texts = texts;
    this.streams = new EventStreams<>(open, LASTS, this::send);
  }

  /**
   * A page that waits for its texts.
   *
   * @param act the act
   * @param address the address of the page
   * @param frame the frame of the request that opened the stream, for its words
   */
  private record Waiting(ActIdentifier act, ActAddress address, Frame frame) {}

  /**
   * Returns the page of the act at the address of the request. Answers 404 if the address is none
   * of the forms of {@link ActAddress}, if no act has its ELI, or if the act does not have its
   * language, its amending act or its compared act. Answers 503 with a page that says so if the
   * Publications Office did not answer in time.
   *
   * <p>It is the answer of the address also to a request that accepts any type: only a request that
   * accepts server-sent events and not HTML gets {@link #preparation}.
   */
  @GetMapping(
      path = "/eli/**",
      produces = {MediaType.TEXT_HTML_VALUE, MediaType.ALL_VALUE})
  CompletableFuture<ResponseEntity<ComposeHtml>> act(
      HttpServletRequest request,
      @RequestParam(name = "with", required = false) @Nullable String with,
      @RequestParam(name = "changes", required = false) @Nullable String changes,
      Frame frame) {
    var path = ServletRequestPathUtils.getParsedRequestPath(request).pathWithinApplication();
    if (isGone(path.value())) {
      return CompletableFuture.completedFuture(gone(frame));
    }
    var detailPath = DETAIL.matcher(path.value());
    var fragment = detailPath.matches();
    var parsed = ActAddress.parse(fragment ? detailPath.group(1) : path.value(), with, changes);
    if (parsed.isEmpty()) {
      return CompletableFuture.completedFuture(noPage(frame));
    }
    var address = parsed.orElseThrow();
    ActDetailAddress detail;
    try {
      var amendment = request.getParameter("amendment");
      if (fragment) {
        var key = UriUtils.decode(detailPath.group(3), StandardCharsets.UTF_8);
        if (key.isEmpty()) {
          return CompletableFuture.completedFuture(noPage(frame));
        }
        detail =
            "changes".equals(detailPath.group(2))
                ? detailAddress(address, key, null, amendment)
                : detailAddress(address, request.getParameter("change"), key, amendment);
      } else {
        detail =
            detailAddress(
                address,
                request.getParameter("change"),
                request.getParameter("history"),
                amendment);
      }
    } catch (IllegalArgumentException e) {
      return CompletableFuture.completedFuture(noPage(frame));
    }
    // A copy: the time limit is of this request, not of the lookup that other requests share.
    return lookups
        .lookUp(address.eli())
        .copy()
        .orTimeout(WAIT.toMillis(), TimeUnit.MILLISECONDS)
        .handle((act, failure) -> {
          if (failure != null) {
            LOG.debug("No answer for {} from the Publications Office", address.path(), failure);
            return notAnswered(frame, address);
          }
          return act.map(found -> page(frame, address, found, detail, fragment))
              .orElseGet(() -> noAct(frame));
        });
  }

  /** Returns the address of the detail that the values name, or null if they name none. */
  private static @Nullable ActDetailAddress detailAddress(
      ActAddress address,
      @Nullable String change,
      @Nullable String history,
      @Nullable String amendment) {
    if (change == null && history == null && amendment == null) {
      return null;
    }
    return new ActDetailAddress(
        address,
        change == null ? null : DifferenceId.ofPath(change),
        history == null ? null : ProvisionId.ofPath(history),
        amendment == null ? null : new ActIdentifier(amendment));
  }

  /**
   * Returns the progress of the preparation of the texts of the page at the address of the request,
   * as server-sent events. Each event without a name has the words of the progress, as HTML, when
   * the stream opens and each time the preparation of the act in the language changes. When the
   * page no longer waits, the event {@code settled} ends the stream, and the page loads its
   * content. The stream also ends after {@link #LASTS}, or when the reader leaves the page.
   *
   * <p>Answers 404 if the address is none of the forms of {@link ActAddress}, if no act has its
   * ELI, or if the act has no version in its language. Answers 503 if the Publications Office did
   * not answer in time.
   */
  @GetMapping(path = "/eli/**", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  SseEmitter preparation(
      HttpServletRequest request,
      @RequestParam(name = "with", required = false) @Nullable String with,
      @RequestParam(name = "changes", required = false) @Nullable String changes,
      Frame frame) {
    var address = addressOf(request, with, changes);
    var act = found(address);
    LOG.debug("A page of {} in {} follows its preparation", act.id(), address.language());
    return streams.open(new Waiting(act.id(), address, frame));
  }

  /**
   * Tries again the texts of the act in the language of the address that failed in a way that
   * trying again may help, and sends the reader back to the page with 303. Answers 404 as {@link
   * #preparation} does.
   */
  @PostMapping(path = "/eli/**")
  ResponseEntity<Void> retry(
      HttpServletRequest request,
      @RequestParam(name = "with", required = false) @Nullable String with,
      @RequestParam(name = "changes", required = false) @Nullable String changes) {
    var address = addressOf(request, with, changes);
    var act = found(address);
    var language = address.language();
    if (texts.preparation(act, language).retryable()) {
      texts.retry(act, language);
      LOG.info("Trying again the texts of {} in {} that failed, for a page", act.id(), language);
    }
    return ResponseEntity.status(HttpStatus.SEE_OTHER)
        .header(HttpHeaders.LOCATION, address.href())
        .build();
  }

  /** Sends the state of the preparation to the streams of the pages of the act in the language. */
  @EventListener
  void on(Broadcast<PreparationChanged> broadcast) {
    var changed = broadcast.event();
    streams.changed(waiting ->
        waiting.address().language() == changed.language() && waiting.act().equals(changed.act()));
  }

  /**
   * Sends the progress of the page's preparation, or the event {@code settled} if the page no
   * longer waits for its texts.
   *
   * @return whether the page no longer waits, so the stream ends
   */
  private boolean send(SseEmitter emitter, Waiting waiting) throws IOException {
    var preparing = preparing(waiting);
    if (preparing.isPresent()) {
      var progress = ActViews.progress(waiting.frame(), preparing.orElseThrow().preparation());
      emitter.send(SseEmitter.event().data(progress.render()));
      return false;
    }
    emitter.send(SseEmitter.event().name(SETTLED).data(""));
    return true;
  }

  /** Returns the state of a waiting page, if it still waits for its texts. */
  private Optional<ActPage.Preparing> preparing(Waiting waiting) {
    var address = waiting.address();
    try {
      return pages
                  .open(waiting.act(), address.language(), selection(address), address.with())
                  .texts()
              instanceof ActPage.Preparing preparing
          ? Optional.of(preparing)
          : Optional.empty();
    } catch (NotCatalogued | NoSuchAct e) {
      // The page that loads says what it is.
      LOG.debug("The page {} no longer waits: {}", address.href(), e.toString());
      return Optional.empty();
    }
  }

  private static ActAddress addressOf(
      HttpServletRequest request, @Nullable String with, @Nullable String changes) {
    var path = ServletRequestPathUtils.getParsedRequestPath(request).pathWithinApplication();
    if (isGone(path.value())) {
      throw Requests.notFound();
    }
    return ActAddress.parse(path.value(), with, changes).orElseThrow(Requests::notFound);
  }

  /** Returns the act of the address if it has a version in the language of the address. */
  private Act found(ActAddress address) {
    Optional<Act> act;
    try {
      act =
          lookups
              .lookUp(address.eli())
              .copy()
              .orTimeout(WAIT.toMillis(), TimeUnit.MILLISECONDS)
              .join();
    } catch (CompletionException e) {
      LOG.debug("No answer for {} from the Publications Office", address.path(), e);
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, null, e);
    }
    return act.filter(found -> hasText(found, address.language())).orElseThrow(Requests::notFound);
  }

  /** Returns whether the act has a version in {@code language}. */
  private static boolean hasText(Act act, Language language) {
    return act.timeline().versions().stream()
        .anyMatch(version -> version.languages().contains(language));
  }

  private static ActPages.Selection selection(ActAddress address) {
    return switch (address.text()) {
      case ActAddress.Text.Last ignored -> new ActPages.Selection.Last();
      case ActAddress.Text.Adopted ignored -> new ActPages.Selection.Adopted();
      case ActAddress.Text.After(var amendment) -> new ActPages.Selection.After(amendment);
    };
  }

  private ResponseEntity<ComposeHtml> page(
      Frame frame,
      ActAddress address,
      Act act,
      @Nullable ActDetailAddress detail,
      boolean fragment) {
    var language = address.language();
    if (!hasText(act, language)) {
      return noPage(frame);
    }
    ActPage page;
    try {
      page = pages.open(act.id(), language, selection(address), address.with());
    } catch (NotCatalogued e) {
      return notAnswered(frame, address);
    } catch (NoSuchAct e) {
      return noAct(frame);
    }
    if ((address.text() instanceof ActAddress.Text.After(var amendment)
            && !pages.amends(page, amendment))
        || (address.with() != null && !pages.lists(page, address.with()))) {
      return noPage(frame);
    }
    // A detail opens only in texts that are ready. Until then the page shows the state of its
    // texts.
    var ready = page.texts() instanceof ActPage.Ready;
    var opened = detail == null || !ready ? Optional.<ActDetail>empty() : detail(page, detail);
    if (detail != null && ready && opened.isEmpty()) {
      return noPage(frame);
    }
    var html =
        opened.isPresent() && fragment
            ? ActDetails.actDetail(frame, opened.orElseThrow())
            : ActViews.act(
                frame,
                address,
                page,
                (address.changesHidden() ? plain(page) : ready(page)).orElse(null),
                opened.orElse(null));
    return ResponseEntity.ok().contentType(Requests.HTML).body(html);
  }

  private Optional<ActDetail> detail(ActPage page, ActDetailAddress address) {
    var provision = address.getProvision();
    var difference = address.getDifference();
    var amendment = address.getAmendment();
    if (provision == null) {
      return difference == null || amendment != null
          ? Optional.empty()
          : pages.change(page, difference).map(change -> wording(page, address, change));
    }
    if (difference != null
        && (!difference.path().equals(provision.path())
            || page.changes().stream().noneMatch(change -> change.id().equals(difference)))) {
      return Optional.empty();
    }
    if (!pages.hasAHistory(page, provision)) {
      return Optional.empty();
    }
    var history = pages.history(page, provision);
    if (amendment == null) {
      return history.map(each -> new ActDetail.History(address, each));
    }
    return history.flatMap(each ->
        each.changes().stream()
            .filter(entry -> entry.reference().act().equals(amendment))
            .findFirst()
            .flatMap(entry -> {
              var historical =
                  pages.open(
                      page.act(), page.language(), new ActPages.Selection.After(amendment), null);
              if (!(historical.texts() instanceof ActPage.Ready)) {
                // The texts of the amending act are not ready, so the history opens in its place.
                return Optional.of(new ActDetail.History(address, each));
              }
              return pages
                  .historicalChange(historical, each, entry)
                  .map(change -> wording(historical, address, change, provision));
            }));
  }

  private ActDetail.Wording wording(
      ActPage text, ActDetailAddress address, ActPage.OpenChange change) {
    return wording(text, address, change, change.provision());
  }

  private ActDetail.Wording wording(
      ActPage text, ActDetailAddress address, ActPage.Wording change, ProvisionId provision) {
    var ready = (ActPage.Ready) text.texts();
    var history =
        address.getProvision() != null || pages.hasAHistory(text, provision) ? provision : null;
    var earlier = ready.earlier();
    return new ActDetail.Wording(
        address,
        change,
        history,
        earlier == null ? null : image(earlier.id()),
        image(ready.later().id()));
  }

  private @Nullable ImageBinding image(TextId text) {
    return images.of(text).getCurrent();
  }

  /** Gathers the text of a page whose texts are ready, with the images of its two texts. */
  private Optional<ReadyText> ready(ActPage page) {
    if (!(page.texts()
        instanceof ActPage.Ready(ActPage.@Nullable StoredText earlier, ActPage.StoredText later))) {
      return Optional.empty();
    }
    return pages
        .text(page)
        .map(text ->
            new ReadyText(text, image(later.id()), earlier == null ? null : image(earlier.id())));
  }

  /** Gathers the text after the selected act as it reads, without the changes, with its images. */
  private Optional<ReadyText> plain(ActPage page) {
    return pages
        .plainText(page)
        .map(plain ->
            new ReadyText(
                new ActText<>(plain.element(), List.of()), image(plain.text().id()), null));
  }

  private static ResponseEntity<ComposeHtml> noPage(Frame frame) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .contentType(Requests.HTML)
        .body(ActViews.noPage(frame));
  }

  /**
   * Returns whether {@code path} has a form of address of the pages before The act: a day, {@code
   * /history} or {@code /history/{celex}} after the language, or {@code /compare}. The day of a
   * corrigendum is part of its ELI.
   */
  private static boolean isGone(String path) {
    var segments = List.of(path.split("/", -1));
    var last = segments.getLast();
    return IntStream.range(0, segments.size())
            .anyMatch(index ->
                DAY.matcher(segments.get(index)).matches()
                    && (index == 0 || !"corrigendum".equals(segments.get(index - 1))))
        || segments.contains("compare")
        || "history".equals(last)
        || (segments.size() > 1
            && "history".equals(segments.get(segments.size() - 2))
            && isAmendingAct(last));
  }

  /**
   * Returns whether {@code segment} has the form of the CELEX number of an amending act. A
   * provision path such as {@code title} or {@code art_5} also passes {@link
   * ActIdentifier#isCelex}.
   */
  private static boolean isAmendingAct(String segment) {
    if (!ActIdentifier.isCelex(segment)) {
      return false;
    }
    var act = new ActIdentifier(segment);
    return act.numbered().isPresent() || act.corrigendum();
  }

  private static ResponseEntity<ComposeHtml> gone(Frame frame) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .contentType(Requests.HTML)
        .body(ActViews.addressGone(frame));
  }

  private static ResponseEntity<ComposeHtml> noAct(Frame frame) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .contentType(Requests.HTML)
        .body(ActViews.noAct(frame));
  }

  private static ResponseEntity<ComposeHtml> notAnswered(Frame frame, ActAddress address) {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .header(HttpHeaders.RETRY_AFTER, RETRY_AFTER)
        .contentType(Requests.HTML)
        .body(ActViews.notAnswered(frame, address.href()));
  }
}
