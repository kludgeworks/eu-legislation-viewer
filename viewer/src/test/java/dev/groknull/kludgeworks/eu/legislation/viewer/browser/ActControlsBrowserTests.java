// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.browser;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.Cookie;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.List;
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
  void countsTheChangeAtTheReadingLineAndAtTheEnd() {
    var count = changeCount();
    var page = page();
    page.setViewportSize(1440, 900);
    page.navigate(baseUrl() + AFTER_2026_449);
    var at = page.locator(".which [data-step-at]");
    var previous = stepButton("Previous");
    var next = stepButton("Next");

    assertThat(at).hasText(count + " changes");
    assertThat(
            page.locator(".which")
                .evaluate(
                    """
                    line => line.offsetHeight < 2 * parseFloat(getComputedStyle(line).lineHeight)
                    """))
        .as("the line of the page is one line at 1440 px")
        .isEqualTo(true);
    assertThat(previous).isDisabled();
    assertThat(next).isEnabled();
    assertThat(page.locator(".which a.count")).isHidden();
    assertThat(page.locator(".next-change").first()).isHidden();
    assertThat(page.locator(".act-sign[aria-current]")).hasCount(0);

    next.click();
    assertThat(at).hasText("Change 1 of " + count);
    assertThat(previous).isDisabled();
    next.click();
    assertThat(at).hasText("Change 2 of " + count);
    assertThat(previous).isEnabled();

    page.evaluate("window.scrollBy(0, -12)");
    assertThat(at).hasText("Change 1 of " + count);

    page.keyboard().press("End");
    assertThat(at).hasText("Change " + count + " of " + count);
    assertThat(next).isDisabled();
    assertThat(previous).isEnabled();

    page.keyboard().press("Home");
    assertThat(at).hasText(count + " changes");
    assertThat(previous).isDisabled();
  }

  @Test
  void keepsKeyboardFocusAndMarksTheCurrentChangeInBothThemes() {
    var count = changeCount();
    var page = page();
    page.setViewportSize(1440, 900);
    page.navigate(baseUrl() + AFTER_2026_449);
    var at = page.locator(".which [aria-live=polite]");
    var next = stepButton("Next");
    var previous = stepButton("Previous");
    next.focus();

    for (var step = 1; step <= 4; step++) {
      page.keyboard().press("Enter");
      assertThat(next).isFocused();
      assertThat(at).hasText("Change " + step + " of " + count);
    }
    var fourth = page.locator("a.act-sign[data-step='4']");
    assertThat(fourth).hasAttribute("aria-current", "true");
    assertThat(page.locator("a.act-sign[aria-current]")).hasCount(1);

    for (var theme : new String[] {"light", "dark"}) {
      page.locator("html").evaluate("(html, theme) => html.dataset.theme = theme", theme);
      assertThat(fourth).hasCSS("outline-style", "solid");
      assertThat(
              fourth.evaluate(
                  "sign => { const style = getComputedStyle(sign);"
                      + " return style.outlineColor === style.color; }"))
          .isEqualTo(true);
    }

    previous.focus();
    for (var step = 3; step >= 1; step--) {
      page.keyboard().press("Enter");
      assertThat(previous).isFocused();
      assertThat(at).hasText("Change " + step + " of " + count);
    }
    assertThat(previous).isDisabled();
    assertThat(fourth).not().hasAttribute("aria-current", "true");
  }

  @Test
  void keepsTheLineAtTheTopAndTheChangeBelowIt() {
    var page = page();
    for (var width : new int[] {1440, 900, 720}) {
      page.setViewportSize(width, 900);
      page.navigate(baseUrl() + AFTER_2026_449);
      assertThat(page.locator("body > :first-child")).hasClass("site-notice");
      var next = stepButton("Next");
      next.click();
      next.click();
      assertThat(
              page.evaluate(
                  "document.querySelector('.site-notice').getBoundingClientRect().bottom"))
          .as("the notice has scrolled away at %d px", width)
          .isInstanceOfSatisfying(
              Number.class, bottom -> assertThat(bottom.doubleValue()).isNegative());
      assertThat(page.locator(".which [data-step-at]")).hasText("Change 2 of " + changeCount());
      assertThat(
              page.evaluate(
                  """
                  () => {
                    const line = document.querySelector('.which');
                    const box = line.getBoundingClientRect();
                    const sign = document.querySelector('.act-sign[data-step="2"]');
                    const gap = parseFloat(getComputedStyle(line).marginBlockEnd);
                    const margin = parseFloat(getComputedStyle(sign).scrollMarginBlockStart);
                    return Math.abs(box.top) <= 1
                        && margin >= box.bottom + gap
                        && Math.abs(sign.getBoundingClientRect().top - box.bottom - gap) <= 1;
                  }
                  """))
          .as("the line is at the top and the sign is at the reading line at %d px", width)
          .isEqualTo(true);
      for (var name : new String[] {"Previous", "Next"}) {
        stepButton(name).click(new Locator.ClickOptions().setTrial(true));
      }
      assertFitsViewport();
    }
  }

  @Test
  void opensTheLanguageControlWithoutScriptsAndWithoutMovingThePage() {
    var page = page();
    page.route("**/*.js", Route::abort);
    for (var width : new int[] {1440, 900, 720}) {
      page.setViewportSize(width, 900);
      page.navigate(baseUrl() + AFTER_2026_449);
      var menu = page.locator(".site-bar details.act-languages");
      var summary = menu.locator("summary");
      assertThat(summary).hasText("English");
      assertThat(summary).hasAccessibleName("Language: English");
      assertThat(menu.locator("ul")).isHidden();
      assertThat(page.locator(".site-bar nav")).hasCount(0);
      if (width >= 900) {
        assertThat(
                page.locator(".site-bar")
                    .evaluate(
                        """
                        bar => {
                          const summary = bar.querySelector("summary").getBoundingClientRect();
                          return [".name", ".find", ".theme-switch"].every(selector => {
                            const box = bar.querySelector(selector).getBoundingClientRect();
                            return box.top < summary.bottom && box.bottom > summary.top;
                          });
                        }
                        """))
            .as("the site bar fits one row at %d px", width)
            .isEqualTo(true);
      }

      var heading = page.locator(".act-head");
      var before = heading.evaluate("heading => heading.getBoundingClientRect().top");
      summary.press("Enter");
      assertThat(menu.locator("ul")).isVisible();
      assertThat(menu.locator("a[aria-current=page]")).hasText("English");
      assertThat(menu.locator("a[aria-current=page]")).hasAttribute("lang", "en");
      assertThat(menu.locator("a[aria-current=page]")).hasAttribute("hreflang", "en");
      assertThat(menu.locator("a[hreflang=nl]")).hasAttribute("lang", "nl");
      assertThat(menu.locator("a[hreflang=nl]"))
          .hasAttribute("href", AFTER_2026_449.replace("/eng/", "/nld/"));
      assertThat(heading.evaluate("heading => heading.getBoundingClientRect().top"))
          .isEqualTo(before);
      assertThat(
              menu.locator("ul")
                  .evaluate(
                      """
                      list => {
                        const box = list.getBoundingClientRect();
                        return box.left >= 0 && box.right <= innerWidth && box.bottom <= innerHeight;
                      }
                      """))
          .isEqualTo(true);
      assertFitsViewport();
    }
  }

  @Test
  void givesTheFirstThreeTabStopsToTheSkipLinksAndFocusesTheirTargets() {
    var page = page();
    var links =
        new String[] {"Skip to the text", "Skip to the outline", "Skip to the amending acts"};
    var targets = new String[] {"#act-text", "#act-outline", "#act-acts"};
    for (var i = 0; i < links.length; i++) {
      page.navigate(baseUrl() + AFTER_2026_449);
      for (var j = 0; j <= i; j++) {
        page.keyboard().press("Tab");
        var link = page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(links[j]));
        assertThat(link).isFocused();
        assertThat(link).hasCSS("clip-path", "none");
      }
      page.keyboard().press("Enter");
      assertThat(page.locator(targets[i])).isFocused();
    }
  }

  @Test
  void showsTheSelectedAmendingActWithoutScrollingThePage() {
    var page = page();
    page.setViewportSize(1440, 900);
    page.navigate(baseUrl() + AFTER_2026_449);
    var list = page.locator(".act-acts .lines");
    assertThat(list.locator("a[aria-current=page] .number")).hasText("2026/449");
    page.waitForFunction(
        "document.querySelector('.act-acts .lines').scrollTop > 0",
        null,
        new Page.WaitForFunctionOptions().setTimeout(5000));
    assertThat(
            list.evaluate(
                """
                list => {
                  const selected = list.querySelector('[aria-current=page]').getBoundingClientRect();
                  const box = list.getBoundingClientRect();
                  return selected.top >= box.top - 1 && selected.bottom <= box.bottom + 1;
                }
                """))
        .isEqualTo(true);
    assertThat(page.evaluate("window.scrollY")).isEqualTo(0);
    var compare = page.getByLabel("Compare with a different amending act");
    assertThat(compare).isInViewport();
    assertThat(page.locator(".act-acts .compare button")).isInViewport();
    assertThat(compare.evaluate("field => field.closest('.lines') === null")).isEqualTo(true);
  }

  @Test
  void namesTheTextRegionAndAlignsTheOutlineWithTheTitleAndTheBar() {
    var page = page();
    page.setViewportSize(1440, 900);
    page.navigate(baseUrl() + AFTER_2026_449);
    assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("This text")))
        .isVisible();
    assertThat(
            page.evaluate(
                """
                () => {
                  const [outline, title, name] = ['.act-outline', '.act-head h1', '.site-bar .name']
                      .map(selector => document.querySelector(selector).getBoundingClientRect().left);
                  return outline === title && title === name;
                }
                """))
        .isEqualTo(true);
  }

  @Test
  void marksTheTitlesAndLegalTextWithTheirLanguage() {
    var page = page();
    page.context().addCookies(List.of(new Cookie("language", "en-XA").setUrl(baseUrl())));
    page.navigate(baseUrl() + AFTER_2026_449);
    assertThat(page.locator("html")).hasAttribute("lang", "en-XA");
    assertThat(page.locator("head title")).hasAttribute("lang", "en");
    assertThat(page.locator(".act-head h1")).hasAttribute("lang", "en");
    var titles = page.locator(".act-acts .line .title");
    assertThat(titles.first()).isAttached();
    assertThat(page.locator(".act-acts .line .title:not([lang=en])")).hasCount(0);
    assertThat(page.locator(".act-text [lang=en] .legal-text")).isVisible();
  }

  @Test
  void marksOnlyTheWordsOfTheActWithTheLanguageOfTheAct() {
    var page = page();
    page.context().addCookies(List.of(new Cookie("language", "en-XA").setUrl(baseUrl())));
    page.navigate(baseUrl() + AFTER_2026_449);
    for (var viewerWords :
        new String[] {".act-sign", ".next-change", "[data-act-detail-slot]", "a.tag"}) {
      var elements = page.locator(".act-text " + viewerWords);
      assertThat(elements.first()).isAttached();
      assertThat(
              elements.evaluateAll(
                  """
                  elements => elements.every(
                      element => element.closest('[lang]').getAttribute('lang') === 'en-XA')
                  """))
          .as("the language of %s", viewerWords)
          .isEqualTo(true);
    }
    assertThat(
            page.locator(".act-text .legal-text")
                .evaluate("text => text.closest('[lang]').getAttribute('lang')"))
        .isEqualTo("en");

    var point = page.locator("[id=\"anx/pnt_8.1.2.3/pnt_c\"]");
    point.locator(".act-sign").first().click();
    var change = point.locator(".open-change");
    assertThat(change).isFocused();
    assertThat(change.evaluate("change => change.closest('[lang]').getAttribute('lang')"))
        .isEqualTo("en-XA");
    assertThat(change.locator(".wording-side > [lang]").first()).isAttached();
    assertThat(
            change
                .locator(".wording-side > [lang]")
                .evaluateAll("sides => sides.every(side => side.getAttribute('lang') === 'en')"))
        .isEqualTo(true);
    assertThat(
            change
                .locator(".summary, .links a")
                .evaluateAll(
                    """
                    words => words.every(
                        word => word.closest('[lang]').getAttribute('lang') === 'en-XA')
                    """))
        .isEqualTo(true);
  }

  @Test
  void closesTheLanguageControlOnEscapeAndWhenTheFocusOrAClickLeavesIt() {
    var page = page();
    page.setViewportSize(1440, 900);
    page.navigate(baseUrl() + AFTER_2026_449);
    var menu = page.locator(".site-bar details.act-languages");
    var summary = menu.locator("summary");
    var list = menu.locator("ul");

    summary.focus();
    page.keyboard().press("Enter");
    assertThat(list).isVisible();
    page.keyboard().press("Escape");
    assertThat(list).isHidden();
    assertThat(summary).isFocused();

    page.keyboard().press("Enter");
    assertThat(list).isVisible();
    for (var tabs = 0;
        tabs < 40
            && Boolean.TRUE.equals(menu.evaluate("menu => menu.contains(document.activeElement)"));
        tabs++) {
      page.keyboard().press("Tab");
    }
    assertThat(menu.evaluate("menu => menu.contains(document.activeElement)")).isEqualTo(false);
    assertThat(list).isHidden();

    summary.click();
    assertThat(list).isVisible();
    page.locator(".act-head h1").click();
    assertThat(list).isHidden();
  }

  @Test
  void keepsNoScrollAreaOfItsOwnInTheListOfActsBelowTheWidthOfThreeColumns() {
    var page = page();
    page.setViewportSize(720, 900);
    page.navigate(baseUrl() + AFTER_2026_449);
    var list = page.locator(".act-acts .lines");
    assertThat(list).hasCSS("overflow-y", "visible");
    assertThat(list).hasCSS("max-block-size", "none");
    assertThat(list.evaluate("list => list.scrollHeight <= list.clientHeight")).isEqualTo(true);
  }

  private Locator stepButton(String name) {
    return page()
        .getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(name).setExact(true));
  }

  private int changeCount() {
    return pages
        .open(
            new ActIdentifier("32015R1998"),
            Language.ENG,
            new ActPages.Selection.After(new ActIdentifier("32026R0449")),
            null)
        .count();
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
    assertThat(page.locator(".act-text .change-sign").count()).isPositive();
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
    assertThat(streams.get()).isEqualTo(1);
  }

  private void assertFitsViewport() {
    assertThat(page().evaluate("document.documentElement.scrollWidth <= window.innerWidth"))
        .isEqualTo(true);
  }
}
