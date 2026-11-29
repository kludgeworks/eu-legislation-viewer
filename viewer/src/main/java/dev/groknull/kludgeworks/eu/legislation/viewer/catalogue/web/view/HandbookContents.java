// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import java.util.List;

/**
 * The contents beside a page of reference: the sections of the About page, then the sections of the
 * documentation of the API. The two pages show the same contents. A link to a section of the page
 * itself is {@code #name}, and a link to a section of the other page has its address.
 *
 * @param about the address of the About page, or the empty string on the About page
 * @param docs the address of the documentation of the API, or the empty string on that page
 * @param resources the resources of the API, in order
 * @param problems the problem types of the API, in order
 */
public record HandbookContents(
    String about, String docs, List<ApiResourceView> resources, List<ApiTermView> problems) {
  private static final String ABOUT = "/about";
  private static final String DOCS = "/api/docs";

  public HandbookContents {
    resources = List.copyOf(resources);
    problems = List.copyOf(problems);
  }

  /** Returns the contents as the About page shows them. */
  public static HandbookContents ofAbout(
      List<ApiResourceView> resources, List<ApiTermView> problems) {
    return new HandbookContents("", DOCS, resources, problems);
  }

  /** Returns the contents as the documentation of the API shows them. */
  public static HandbookContents ofDocs(
      List<ApiResourceView> resources, List<ApiTermView> problems) {
    return new HandbookContents(ABOUT, "", resources, problems);
  }
}
