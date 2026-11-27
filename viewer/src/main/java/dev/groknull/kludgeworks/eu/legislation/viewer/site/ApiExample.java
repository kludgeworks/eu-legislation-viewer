// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * An example of the documentation of the API: one real exchange, as a documenting test recorded it
 * ({@code api/snippets/<name>/example.json}).
 *
 * @param method the method of the request, for example GET
 * @param path the path of the request, with its query
 * @param status the status of the answer, for example 200
 * @param reason the reason of the status, for example OK
 * @param headers the headers of the answer, in order
 * @param body the body of the answer, or null if it has none
 * @param curl the request as a curl command
 */
public record ApiExample(
    String method,
    String path,
    int status,
    String reason,
    List<Header> headers,
    @Nullable String body,
    String curl) {

  public ApiExample {
    headers = List.copyOf(headers);
  }

  /**
   * A header of an answer.
   *
   * @param name its name
   * @param value its value
   */
  public record Header(String name, String value) {}
}
