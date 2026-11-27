// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import java.util.List;
import org.springframework.hateoas.server.mvc.WebMvcLinkBuilder;
import org.springframework.hateoas.server.mvc.WebMvcLinkBuilderFactory;

/**
 * Makes a link to a handler of the API that takes its address as one argument, an {@link
 * ApiActAddress} or an {@link ApiTextAddress}. It is {@code WebMvcLinkBuilder.linkTo} with {@link
 * ApiActAddressResolver}, which writes the address into the path of the link.
 */
final class AddressLinks {
  private static final WebMvcLinkBuilderFactory LINKS = new WebMvcLinkBuilderFactory();

  static {
    LINKS.setUriComponentsContributors(List.of(new ApiActAddressResolver()));
  }

  private AddressLinks() {}

  /**
   * Returns a link to the handler that {@code invocation} calls, with its arguments. For example,
   * {@code linkTo(methodOn(ApiHistoryController.class).overTime(address))}.
   */
  static WebMvcLinkBuilder linkTo(Object invocation) {
    return LINKS.linkTo(invocation);
  }
}
