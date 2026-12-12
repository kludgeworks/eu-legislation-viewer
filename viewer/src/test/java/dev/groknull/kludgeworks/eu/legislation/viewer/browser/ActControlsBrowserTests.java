// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.browser;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.AriaRole;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The controls of the line of The act: the step to the previous and the next change, and the
 * changes hidden and shown again. The number of changes comes from the read model.
 */
class ActControlsBrowserTests extends ViewerBrowserTest {
  private static final String AFTER_2026_449 = "/eli/reg_impl/2015/1998/eng/after/32026R0449";

  @Autowired ActPages pages;

  @Test
  void stepsToTheNextAndThePreviousChangeAndFollowsTheReader() {
    var count =
        pages
            .open(
                new ActIdentifier("32015R1998"),
                Language.ENG,
                new ActPages.Selection.After(new ActIdentifier("32026R0449")),
                null)
            .count();
    var page = page();
    page.setViewportSize(1440, 900);
    page.navigate(baseUrl() + AFTER_2026_449);
    var at = page.locator(".which [data-step-at]");
    var previous =
        page.getByRole(
            AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Previous").setExact(true));
    var next =
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Next").setExact(true));

    assertThat(at).hasText("Change 1 of " + count);
    assertThat(previous).isDisabled();
    assertThat(next).isEnabled();
    assertThat(page.locator(".which a.count")).isHidden();
    assertThat(page.locator(".next-change").first()).isHidden();
    org.assertj.core.api.Assertions.assertThat(
            page.evaluate(
                "() => { const which = document.querySelector('.which'); return which.offsetHeight"
                    + " < 2 * parseFloat(getComputedStyle(which).lineHeight); }"))
        .as("the line of the page is one line at 1440 px")
        .isEqualTo(true);

    next.click();
    var second = page.locator("a.act-sign[data-step='2']");
    assertThat(second).isFocused();
    assertThat(second).hasAttribute("aria-current", "step");
    assertThat(at).hasText("Change 2 of " + count);
    assertThat(previous).isEnabled();

    previous.press("Enter");
    var first = page.locator("a.act-sign[data-step='1']");
    assertThat(first).isFocused();
    assertThat(second).not().hasAttribute("aria-current", "step");
    assertThat(at).hasText("Change 1 of " + count);
    assertThat(previous).isDisabled();

    page.locator("a.act-sign[data-step='" + count + "']")
        .evaluate("sign => sign.scrollIntoView({ block: 'start' })");
    assertThat(at).hasText("Change " + count + " of " + count);
    assertThat(next).isDisabled();
    assertThat(previous).isEnabled();
  }

  /**
   * The line that says which text this is stays below the notice while the reader steps: it is in
   * view, "Next" can be clicked, and the sign of the change in view is not under it.
   */
  @Test
  void keepsTheLineInViewAndTheChangeBelowIt() {
    var page = page();
    page.setViewportSize(1440, 900);
    page.navigate(baseUrl() + AFTER_2026_449);
    var next =
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Next").setExact(true));
    for (var step = 0; step < 3; step++) {
      next.click();
    }
    assertThat(page.locator(".which [data-step-at]"))
        .hasText(java.util.regex.Pattern.compile("Change 4 of .*"));
    var tops =
        (java.util.List<?>)
            java.util.Objects.requireNonNull(
                page.evaluate(
                    "() => [document.querySelector('.site-notice').getBoundingClientRect().bottom,"
                        + " document.querySelector('.which').getBoundingClientRect().top,"
                        + " document.querySelector('.which').getBoundingClientRect().bottom,"
                        + " document.querySelector('a.act-sign[aria-current=step]')"
                        + ".getBoundingClientRect().top]"));
    var notice = ((Number) tops.get(0)).doubleValue();
    var line = ((Number) tops.get(1)).doubleValue();
    var lineEnd = ((Number) tops.get(2)).doubleValue();
    var sign = ((Number) tops.get(3)).doubleValue();
    org.assertj.core.api.Assertions.assertThat(line)
        .as("the line sticks below the notice, not under it")
        .isBetween(notice, notice + 12);
    org.assertj.core.api.Assertions.assertThat(sign)
        .as("the sign of the change in view is not under the line")
        .isGreaterThanOrEqualTo(lineEnd);
    next.click();
    assertThat(page.locator(".which [data-step-at]"))
        .hasText(java.util.regex.Pattern.compile("Change 5 of .*"));
  }

  @Test
  void hidesTheChangesAndShowsThemAgain() {
    var page = page();
    page.setViewportSize(1440, 900);
    page.navigate(baseUrl() + AFTER_2026_449);
    page.locator("html").evaluate("html => html.dataset.theme = 'dark'");

    page.locator(".which a.switch").click();
    assertThat(page).hasURL(baseUrl() + AFTER_2026_449 + "?changes=hidden");
    assertThat(page.locator(".which a.switch")).hasText("Show the changes");
    assertThat(page.locator(".act-text .legal-text")).isVisible();
    assertThat(page.locator(".act-text .change-sign")).hasCount(0);
    assertThat(page.locator(".which [data-steps], .which button")).hasCount(0);
    assertThat(page.locator(".act-outline .changed")).hasCount(0);
    assertFitsViewport();

    page.locator(".which a.switch").press("Enter");
    assertThat(page).hasURL(baseUrl() + AFTER_2026_449);
    assertThat(page.locator(".which a.switch")).hasText("Hide the changes");
    assertThat(page.locator(".which [data-step-at]")).isVisible();
    org.assertj.core.api.Assertions.assertThat(page.locator(".act-text .change-sign").count())
        .isPositive();
  }

  /**
   * The words of the progress follow the stream, and the page loads its content at the event {@code
   * settled}. The test puts the state of a page that waits, as {@code PreparingState} writes it, in
   * the place of the text, and answers the stream itself.
   */
  @Test
  void followsTheStreamOfAPreparationAndLoadsTheContentAtItsEnd() {
    var page = page();
    var streams = new java.util.concurrent.atomic.AtomicInteger();
    page.route(
        "**" + AFTER_2026_449,
        route -> {
          var accept = route.request().headers().getOrDefault("accept", "");
          if (accept.contains("text/event-stream") && !accept.contains("text/html")) {
            streams.incrementAndGet();
            route.fulfill(
                new Route.FulfillOptions()
                    .setContentType("text/event-stream")
                    .setBody(
                        "data: The viewer is preparing the texts of this act. 22 of 23 texts are"
                            + " ready.\n\nevent:settled\ndata: \n\n"));
          } else {
            route.resume();
          }
        });
    page.navigate(baseUrl() + AFTER_2026_449);
    var sse = page.evaluate("() => document.querySelector('script[src*=\"htmx.min\"]').src");
    page.addScriptTag(
        new Page.AddScriptTagOptions()
            .setUrl(
                String.valueOf(sse)
                    .replaceFirst("htmx\\.min-[0-9a-f]+\\.js$", "ext/hx-sse.min.js")));
    page.evaluate(
        "address => { const text = document.querySelector('.act-text');"
            + " text.innerHTML = `<div class=\"preparing\" hx-get=\"${address}\""
            + " hx-trigger=\"settled\" hx-select=\".act-page\" hx-target=\"closest .act-page\""
            + " hx-swap=\"outerHTML\"><p class=\"state\" hx-sse:connect=\"${address}\""
            + " hx-sse:close=\"settled\" hx-headers='{\"Accept\":\"text/event-stream\"}'"
            + " hx-config=\"sse.reconnect:false\">0 of 23 texts are ready.</p></div>`;"
            + " htmx.process(text); }",
        AFTER_2026_449);

    assertThat(page.locator(".act-text .preparing")).hasCount(0);
    assertThat(page.locator(".act-text .legal-text")).isVisible();
    assertThat(page.locator(".act-page")).hasCount(1);
    assertThat(page.locator(".which [data-step-at]")).isVisible();
    org.assertj.core.api.Assertions.assertThat(streams.get()).isEqualTo(1);
  }

  private void assertFitsViewport() {
    org.assertj.core.api.Assertions.assertThat(
            page().evaluate("document.documentElement.scrollWidth <= window.innerWidth"))
        .isEqualTo(true);
  }
}
