// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

/**
 * A section of the documentation of the API, which a module gives as a bean: a resource or a
 * problem type. The documentation page shows the sections of all modules, and the catalogue does
 * not know the sections of another module.
 *
 * @param kind a resource or a problem type
 * @param order the place of the section among the sections of its kind. The lowest is first.
 * @param id the anchor of the section on the page. For a problem type, it is its name, for example
 *     {@code text-failed}.
 * @param title the title of the section. For a problem type, it is its name.
 * @param template the template of the section, in the folder of its module. For example, {@code
 *     catalogue/api/resources/act.jte}. It takes the examples of the API as {@code examples}.
 */
public record ApiSection(Kind kind, int order, String id, String title, String template) {

  /** What a section documents. */
  public enum Kind {
    RESOURCE,
    PROBLEM
  }

  /** Returns the section of a resource, with its template. */
  public static ApiSection resource(int order, String id, String title, String template) {
    return new ApiSection(Kind.RESOURCE, order, id, title, template);
  }

  /** Returns the section of a problem type, with its template. Its name is its anchor. */
  public static ApiSection problem(int order, String name, String template) {
    return new ApiSection(Kind.PROBLEM, order, name, name, template);
  }
}
