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
 * @param resources the identifiers and titles of the API resources, in order
 * @param problems the names of the API problem types, in order
 */
public record HandbookContents(
    String about, String docs, List<Resource> resources, List<String> problems) {
  private static final String ABOUT = "/about";
  private static final String DOCS = "/api/docs";

  /** A resource's identifier and title for the contents. */
  public record Resource(String id, String title) {}

  public HandbookContents {
    resources = List.copyOf(resources);
    problems = List.copyOf(problems);
  }

  /** Returns the contents as the About page shows them. */
  public static HandbookContents ofAbout(
      List<ApiResourceView> resources, List<ApiTermView> problems) {
    return contents("", DOCS, resources, problems);
  }

  /** Returns the contents as the documentation of the API shows them. */
  public static HandbookContents ofDocs(
      List<ApiResourceView> resources, List<ApiTermView> problems) {
    return contents(ABOUT, "", resources, problems);
  }

  private static HandbookContents contents(
      String about, String docs, List<ApiResourceView> resources, List<ApiTermView> problems) {
    return new HandbookContents(
        about,
        docs,
        resources.stream().map(resource -> new Resource(resource.id(), resource.title())).toList(),
        problems.stream().map(ApiTermView::name).toList());
  }
}
