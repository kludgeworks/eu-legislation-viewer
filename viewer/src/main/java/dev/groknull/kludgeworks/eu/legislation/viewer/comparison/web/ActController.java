// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Lookups;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NoSuchAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NotCatalogued;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.experimental.compose.servlet.ComposeHtml;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.ServletRequestPathUtils;
import org.springframework.web.util.UriUtils;

/**
 * The place The act: the text after one amending act, with the changes of that act in their
 * position, at the address of the act ({@link ActAddress}). For example, {@code
 * /eli/reg_impl/2015/1998/eng/after/32026R0449}.
 *
 * <p>It finds the act by its ELI. If the catalogue does not have the act yet, it waits for the
 * Publications Office for at most {@link #WAIT}. It asks {@link ActPages} for the page and its
 * text, and gathers the images of the texts. It decides nothing about the law.
 */
/*
 * A handler takes the frame of its page as a Frame, which the site module gives. The check knows
 * only the arguments that Spring gives.
 */
@SuppressWarnings("RequestMappingAnnotation")
@Controller
class ActController {
  private static final Logger LOG = LoggerFactory.getLogger(ActController.class);

  /** How long a page waits for the Publications Office to answer about an act. */
  static final Duration WAIT = Duration.ofSeconds(10);

  /** After how many seconds a reader can try again when the Publications Office did not answer. */
  private static final String RETRY_AFTER = "2";

  private static final Pattern DETAIL = Pattern.compile("^(.+?)/(changes|history)/(.*)$");

  private final Lookups lookups;
  private final ActPages pages;
  private final ImageBindings images;

  ActController(Lookups lookups, ActPages pages, ImageBindings images) {
    this.lookups = lookups;
    this.pages = pages;
    this.images = images;
  }

  /**
   * Returns the page of the act at the address of the request. Answers 404 if the address is none
   * of the forms of {@link ActAddress}, if no act has its ELI, or if the act does not have its
   * language, its amending act or its compared act. Answers 503 with a page that says so if the
   * Publications Office did not answer in time.
   */
  @GetMapping(path = "/eli/**", produces = MediaType.TEXT_HTML_VALUE)
  CompletableFuture<ResponseEntity<ComposeHtml>> act(
      HttpServletRequest request,
      @RequestParam(name = "with", required = false) @Nullable String with,
      Frame frame) {
    var path = ServletRequestPathUtils.getParsedRequestPath(request).pathWithinApplication();
    var detailPath = DETAIL.matcher(path.value());
    var fragment = detailPath.matches();
    var parsed = ActAddress.parse(fragment ? detailPath.group(1) : path.value(), with);
    if (parsed.isEmpty()) {
      return CompletableFuture.completedFuture(noPage(frame));
    }
    var address = parsed.get();
    ActDetailAddress detail;
    try {
      var change = request.getParameter("change");
      var history = request.getParameter("history");
      var amendment = request.getParameter("amendment");
      if (fragment) {
        var key = UriUtils.decode(detailPath.group(3), StandardCharsets.UTF_8);
        if (key.isEmpty()) {
          return CompletableFuture.completedFuture(noPage(frame));
        }
        if (detailPath.group(2).equals("changes")) {
          change = key;
          history = null;
        } else {
          history = key;
        }
      }
      detail =
          change == null && history == null && amendment == null
              ? null
              : new ActDetailAddress(
                  address,
                  change == null ? null : DifferenceId.ofPath(change),
                  history == null ? null : ProvisionId.ofPath(history),
                  amendment == null ? null : new ActIdentifier(amendment));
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

  private ResponseEntity<ComposeHtml> page(
      Frame frame,
      ActAddress address,
      Act act,
      @Nullable ActDetailAddress detail,
      boolean fragment) {
    var language = address.language();
    if (act.versions(language).isEmpty()) {
      return noPage(frame);
    }
    var selection =
        switch (address.text()) {
          case ActAddress.Text.Last ignored -> new ActPages.Selection.Last();
          case ActAddress.Text.Adopted ignored -> new ActPages.Selection.Adopted();
          case ActAddress.Text.After(var amendment) -> new ActPages.Selection.After(amendment);
        };
    ActPage page;
    try {
      page = pages.open(act.id(), language, selection, address.with());
    } catch (NotCatalogued e) {
      return notAnswered(frame, address);
    } catch (NoSuchAct e) {
      return noAct(frame);
    } catch (IllegalArgumentException e) {
      // The compared act has a later text than the selected one.
      return noPage(frame);
    }
    if ((address.text() instanceof ActAddress.Text.After(var amendment) && !amends(page, amendment))
        || (address.with() != null && !lists(page, address.with()))) {
      return noPage(frame);
    }
    var opened = detail == null ? Optional.<ActDetail>empty() : detail(page, detail);
    if (detail != null && opened.isEmpty()) {
      return noPage(frame);
    }
    var html =
        fragment
            ? ActDetails.actDetail(frame, opened.orElseThrow())
            : ActViews.act(frame, address, page, ready(page).orElse(null), opened.orElse(null));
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
    var history = pages.history(page, provision).filter(each -> !each.changes().isEmpty());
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
        address.getProvision() != null
                || text.withAHistory().contains(provision)
                || (provision instanceof ProvisionId.Deleted
                    && pages
                        .history(text, provision)
                        .filter(each -> !each.changes().isEmpty())
                        .isPresent())
            ? provision
            : null;
    return new ActDetail.Wording(
        address,
        change,
        history,
        ready.earlier() == null ? null : images.of(ready.earlier().id()),
        images.of(ready.later().id()));
  }

  /** Gathers the text of a page whose texts are ready, with the images of its two texts. */
  private Optional<ReadyText> ready(ActPage page) {
    if (!(page.texts() instanceof ActPage.Ready(var earlier, var later))) {
      return Optional.empty();
    }
    return pages
        .text(page)
        .map(text ->
            new ReadyText(
                text, images.of(later.id()), earlier == null ? null : images.of(earlier.id())));
  }

  /** Returns whether {@code amendment} is an amending act of the page, not the act as adopted. */
  private static boolean amends(ActPage page, ActIdentifier amendment) {
    return page.amendingActs().stream()
        .anyMatch(line -> !line.adopted() && line.reference().act().equals(amendment));
  }

  /** Returns whether {@code act} is in the list of amending acts of the page. */
  private static boolean lists(ActPage page, ActIdentifier act) {
    return page.amendingActs().stream().anyMatch(line -> line.reference().act().equals(act));
  }

  private static ResponseEntity<ComposeHtml> noPage(Frame frame) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .contentType(Requests.HTML)
        .body(ActViews.noPage(frame));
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
