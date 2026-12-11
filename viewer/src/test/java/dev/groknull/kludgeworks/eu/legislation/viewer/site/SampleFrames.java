// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import org.jspecify.annotations.Nullable;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * The frame of a page, for a test that renders a whole page without Spring MVC. The address of each
 * asset then has no hash.
 */
public final class SampleFrames {
  private SampleFrames() {}

  /** Returns the frame of the page at {@code here}, in the {@code theme} and the {@code words}. */
  public static Frame of(Theme theme, String here, Frame.@Nullable Results results, Words words) {
    return new Frame(theme, here, Frame.Assets.of(new MockHttpServletRequest()), results, words);
  }
}
