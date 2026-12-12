// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import dev.groknull.kludgeworks.eu.legislation.viewer.TestcontainersConfiguration;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/** Gives each test a new page in its own browser context. */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "server.address=127.0.0.1")
@Import({TestcontainersConfiguration.class, BrowserConfiguration.class})
class ViewerBrowserTest {
  @LocalServerPort private int port;
  private @Nullable BrowserContext context;
  private @Nullable Page page;

  @BeforeEach
  void openPage(@Autowired Browser browser) {
    context =
        browser.newContext(
            new Browser.NewContextOptions().setViewportSize(1280, 800).setLocale("en-GB"));
    page = context.newPage();
  }

  @AfterEach
  void closePage() {
    if (context != null) {
      context.close();
    }
  }

  String baseUrl() {
    return "http://127.0.0.1:" + port;
  }

  Page page() {
    return Objects.requireNonNull(page);
  }
}
