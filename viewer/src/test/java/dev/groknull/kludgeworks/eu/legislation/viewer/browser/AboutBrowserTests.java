// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.browser;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class AboutBrowserTests extends ViewerBrowserTest {
  @Test
  void loadsTheStylesAndChangesTheThemeInPlace() {
    var page = page();
    var errors = new ArrayList<String>();
    page.onConsoleMessage(message -> {
      if (message.type().equals("error")) {
        errors.add(message.text());
      }
    });
    page.onPageError(errors::add);
    page.onRequestFailed(request -> errors.add(request.url() + ": " + request.failure()));
    page.onResponse(response -> {
      if (response.status() >= 400) {
        errors.add(response.url() + ": " + response.status());
      }
    });

    page.navigate(baseUrl() + "/about");
    assertThat(page).hasTitle("About · Amendment viewer");
    var styles = page.locator("link[rel=stylesheet]");
    Assertions.assertThat(styles.count()).isPositive();
    Assertions.assertThat(
            styles.evaluateAll("links => links.filter(link => !link.sheet).map(link => link.href)"))
        .isEqualTo(List.of());

    var document = page.locator("html");
    assertThat(document).hasAttribute("data-theme", "system");
    var aboutDocument = page.evaluate("performance.timeOrigin");
    var theme =
        page.waitForResponse(
            response ->
                response.url().equals(baseUrl() + "/theme")
                    && response.request().method().equals("POST"),
            () -> page.locator("theme-switch button[value=dark]").click());
    Assertions.assertThat(theme.status()).isEqualTo(204);
    assertThat(document).hasAttribute("data-theme", "dark");
    Assertions.assertThat(page.evaluate("performance.timeOrigin")).isEqualTo(aboutDocument);
    Assertions.assertThat(errors).isEmpty();
  }

  @Test
  void hasTheSampleAct() {
    var act = page().context().request().get(baseUrl() + "/api/acts/32015R1998");
    Assertions.assertThat(act.status()).isEqualTo(200);
  }
}
