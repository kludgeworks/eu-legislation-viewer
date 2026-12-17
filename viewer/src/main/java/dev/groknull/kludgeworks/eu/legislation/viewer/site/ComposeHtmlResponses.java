// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import org.springframework.experimental.compose.servlet.ComposeHtml;
import org.springframework.experimental.compose.servlet.ComposeHtmlHttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Lets a controller send {@link ComposeHtml} as the body of a response. */
@Component
class ComposeHtmlResponses implements WebMvcConfigurer {

  @Override
  public void configureMessageConverters(HttpMessageConverters.ServerBuilder converters) {
    // Use this converter before Jackson so a request that accepts any type gets HTML.
    converters.addCustomConverter(new ComposeHtmlHttpMessageConverter());
  }
}
