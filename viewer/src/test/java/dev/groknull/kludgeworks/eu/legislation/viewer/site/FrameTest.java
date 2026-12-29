// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class FrameTest {

  // Spring's WebJar resolver finds the files of a WebJar, which have its version in their path.
  private static final String WEBJARS = "/webjars/";

  @Test
  void everyStylesheetScriptAndIconOfThePageIsAFileOfTheViewer() {
    var assets = Frame.Assets.of(new MockHttpServletRequest());
    var paths = new ArrayList<String>(assets.css());
    assets.scripts().forEach(script -> paths.add(script.src()));
    paths.addAll(
        List.of(
            assets.highlight(),
            assets.highlightHttp(),
            assets.examples(),
            assets.actDetail(),
            assets.actSteps(),
            assets.icons().svg(),
            assets.icons().ico(),
            assets.icons().touch()));

    var own = paths.stream().filter(path -> !path.startsWith(WEBJARS)).toList();

    assertThat(own).contains("/css/site.css", "/js/theme.js", "/favicon.svg");
    assertThat(own)
        .filteredOn(path -> FrameTest.class.getResource("/static" + path) == null)
        .as("the assets that are not in static/")
        .isEmpty();
  }
}
