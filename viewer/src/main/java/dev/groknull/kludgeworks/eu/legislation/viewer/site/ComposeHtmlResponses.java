// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import org.springframework.experimental.compose.servlet.ComposeHtml;
import org.springframework.experimental.compose.servlet.ComposeHtmlHttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Lets a handler return a Kotlin view, a {@link ComposeHtml}, as the body of a response, for
 * example of a {@code ResponseEntity} with an entity tag.
 *
 * <p>The converter of the views comes before the default converters. Jackson can also write a
 * {@link ComposeHtml}, so when a request accepts any type and the handler does not say what it
 * produces, the first converter that can write the body decides the type: it must be HTML, not
 * JSON.
 */
@Component
class ComposeHtmlResponses implements WebMvcConfigurer {

  @Override
  public void configureMessageConverters(HttpMessageConverters.ServerBuilder converters) {
    converters.addCustomConverter(new ComposeHtmlHttpMessageConverter());
  }
}
