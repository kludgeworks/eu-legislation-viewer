// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.browser;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import org.junit.jupiter.api.Test;

class ActDetailBrowserTests extends ViewerBrowserTest {
  @Test
  void opensAndClosesAChangeAtItsSign() {
    var page = page();
    var address = baseUrl() + "/eli/reg_impl/2015/1998/eng/after/32026R0449";
    page.setViewportSize(1440, 900);
    page.navigate(address);
    page.locator("html").evaluate("html => html.dataset.theme = 'light'");
    var point = page.locator("[id=\"anx/pnt_8.1.2.3/pnt_c\"]");
    var sign = point.locator(".act-sign").first();
    var change = point.locator(".open-change");
    sign.click();
    assertThat(change).isFocused();
    assertThat(change).containsText("Applies from 1 October 2026");
    assertThat(page).hasURL(address);
    assertFitsViewport();

    page.setViewportSize(640, 800);
    page.locator("html").evaluate("html => html.dataset.theme = 'dark'");
    assertThat(change).isVisible();
    assertFitsViewport();
    change.locator("[data-act-detail-close]").press("Enter");
    assertThat(change).hasCount(0);
    assertThat(sign).isFocused();

    var tag = point.locator(":scope > a.tag");
    tag.press("Enter");
    var history = point.locator(".provision-history");
    assertThat(history).isFocused();
    history.locator("li a").first().click();
    assertThat(change).isFocused();
    assertThat(page).hasURL(address);
    change.locator("[data-act-detail-close]").press("Enter");
    assertThat(tag).isFocused();
  }

  private void assertFitsViewport() {
    org.assertj.core.api.Assertions.assertThat(
            page().evaluate("document.documentElement.scrollWidth <= window.innerWidth"))
        .isEqualTo(true);
  }
}
