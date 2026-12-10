// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.hateoas.server.mvc.UriComponentsContributor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Gives a handler of the API the address of its request as one argument: an {@link
 * ApiComparisonAddress}, the comparison that the address names. It reads the path variables {@code
 * celex}, {@code from}, {@code to} and {@code language} of the mapping of the handler, and the
 * fields {@code fromDay} and {@code toDay} of the query. It also writes them: a link to such a
 * handler gets them from the address that the assembler gives ({@link ComparisonLinks}).
 *
 * <p>The answer is 400 if the CELEX number is not that of an act or a date is not a date, and 404
 * if no language has the code. A handler whose mapping does not have the variables cannot take the
 * argument.
 */
@Component
class ApiComparisonAddressResolver
    implements HandlerMethodArgumentResolver, WebMvcConfigurer, UriComponentsContributor {
  private static final String CELEX = "celex";
  private static final String FROM = "from";
  private static final String TO = "to";
  private static final String LANGUAGE = "language";
  private static final String FROM_DAY = "fromDay";
  private static final String TO_DAY = "toDay";

  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(this);
  }

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return ApiComparisonAddress.class.equals(parameter.getParameterType());
  }

  @Override
  public Object resolveArgument(
      MethodParameter parameter,
      @Nullable ModelAndViewContainer container,
      NativeWebRequest request,
      @Nullable WebDataBinderFactory binders) {
    var variables =
        request.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
    if (!(variables instanceof Map<?, ?> path)
        || !(path.get(CELEX) instanceof String celex)
        || !(path.get(FROM) instanceof String from)
        || !(path.get(TO) instanceof String to)
        || !(path.get(LANGUAGE) instanceof String code)) {
      throw new IllegalStateException(
          "The mapping of " + parameter.getExecutable() + " does not name a comparison.");
    }
    if (!ActIdentifier.isCelex(celex)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a CELEX number of an act.");
    }
    return new ApiComparisonAddress(
        new ActIdentifier(celex),
        date(from),
        date(to),
        Requests.language(code),
        day(request.getParameter(FROM_DAY)),
        day(request.getParameter(TO_DAY)));
  }

  @Override
  public void enhance(
      UriComponentsBuilder builder, @Nullable MethodParameter parameter, @Nullable Object value) {
    if (value instanceof ApiComparisonAddress address) {
      builder.encode();
      builder.uriVariables(
          Map.of(
              CELEX,
              address.act().celex(),
              FROM,
              address.from().toString(),
              TO,
              address.to().toString(),
              LANGUAGE,
              address.language().code().toLowerCase(Locale.ROOT)));
      if (address.fromDay() != null) {
        builder.queryParam(FROM_DAY, address.fromDay());
      }
      if (address.toDay() != null) {
        builder.queryParam(TO_DAY, address.toDay());
      }
    }
  }

  private static @Nullable LocalDate day(@Nullable String text) {
    return text == null ? null : date(text);
  }

  private static LocalDate date(String text) {
    try {
      return LocalDate.parse(text);
    } catch (DateTimeParseException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a date: " + text, e);
    }
  }
}
