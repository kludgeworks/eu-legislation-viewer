// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import java.util.List;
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
 * Gives a handler of the API the address of its request as one argument: an {@link ApiActAddress},
 * the act and the language that the address names, or an {@link ApiTextAddress}, with the version
 * too. It reads the path variables {@code celex}, {@code key} and {@code language} of the mapping
 * of the handler. It also writes them: a link to such a handler gets the variables from the address
 * that the assembler gives ({@link AddressLinks}).
 *
 * <p>The answer is 400 if the CELEX number is not that of an act, and 404 if no language has the
 * code. A handler whose mapping does not have the variables cannot take the argument.
 */
@Component
class ApiActAddressResolver
    implements HandlerMethodArgumentResolver, WebMvcConfigurer, UriComponentsContributor {
  private static final String CELEX = "celex";
  private static final String KEY = "key";
  private static final String LANGUAGE = "language";

  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(this);
  }

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    var type = parameter.getParameterType();
    return ApiActAddress.class.equals(type) || ApiTextAddress.class.equals(type);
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
        || !(path.get(LANGUAGE) instanceof String code)) {
      throw new IllegalStateException(
          "The mapping of " + parameter.getExecutable() + " does not name an act and a language.");
    }
    if (!ActIdentifier.isCelex(celex)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a CELEX number of an act.");
    }
    var act = new ActIdentifier(celex);
    var language = Requests.language(code);
    if (ApiActAddress.class.equals(parameter.getParameterType())) {
      return new ApiActAddress(act, language);
    }
    if (!(path.get(KEY) instanceof String key)) {
      throw new IllegalStateException(
          "The mapping of " + parameter.getExecutable() + " does not name a version.");
    }
    return new ApiTextAddress(act, key, language);
  }

  @Override
  public void enhance(
      UriComponentsBuilder builder, @Nullable MethodParameter parameter, @Nullable Object value) {
    builder.encode();
    switch (value) {
      case ApiActAddress address ->
          builder.uriVariables(
              Map.of(CELEX, address.act().celex(), LANGUAGE, code(address.language())));
      case ApiTextAddress address ->
          builder.uriVariables(
              Map.of(
                  CELEX,
                  address.act().celex(),
                  KEY,
                  address.version(),
                  LANGUAGE,
                  code(address.language())));
      case null, default -> {}
    }
  }

  private static String code(Language language) {
    return ApiActResources.code(language.code());
  }
}
