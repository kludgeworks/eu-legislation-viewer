// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * A fixture of a component: a state of the component that a review must see, with a name. The tests
 * of the components write it, in English and in the pseudo-language.
 *
 * @param component the name of the component, which is the name of its template. For example,
 *     {@code actStatus} for {@code catalogue/components/actStatus.jte}.
 * @param name what the fixture shows. For example, "An act that applies in part".
 * @param input the input of the component, by the names of the parameters of its template, without
 *     the words. A parameter that is not in it is null.
 */
record Fixture(String component, String name, Map<String, @Nullable Object> input) {
  private static final TemplateEngine TEMPLATES =
      TemplateEngine.createPrecompiled(ContentType.Html);

  Fixture {
    input = Collections.unmodifiableMap(new LinkedHashMap<>(input));
  }

  /** Returns the template of the component. */
  String template() {
    return "catalogue/components/" + component + ".jte";
  }

  /** Returns the fixture as its component writes it with {@code words}. */
  String written(Words words) {
    var all = new HashMap<String, @Nullable Object>(input);
    all.put("words", words);
    var output = new StringOutput();
    TEMPLATES.render(template(), all, output);
    return output.toString();
  }
}
