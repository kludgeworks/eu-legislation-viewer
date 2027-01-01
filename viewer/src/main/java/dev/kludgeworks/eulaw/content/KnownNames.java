// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The names of legal-text and of a comparison, by how the legal-text JSON writes them. */
final class KnownNames {
  static final Map<String, Name> ELEMENTS =
      Stream.<Name[]>of(ElementName.values(), Mark.values())
          .flatMap(Arrays::stream)
          .collect(Collectors.toUnmodifiableMap(Name::value, Function.identity()));

  static final Map<String, AttributeKey> ATTRIBUTES =
      Stream.<AttributeKey[]>of(
              AttributeName.values(),
              ChoiceName.values(),
              FlagName.values(),
              MarkAttribute.values(),
              MarkChoice.values())
          .flatMap(Arrays::stream)
          .collect(Collectors.toUnmodifiableMap(AttributeKey::value, Function.identity()));

  private KnownNames() {}
}
