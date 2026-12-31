// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ModificationTest {
  /** The modifications of the schema. */
  static Field[] modifications() {
    return AttributeValues.Modification.class.getFields();
  }

  @ParameterizedTest
  @MethodSource("modifications")
  void readsAndWritesEachModificationOfTheSchema(Field modification) throws IllegalAccessException {
    var word = String.valueOf(modification.get(null));

    assertThat(Modification.of(word).word()).isEqualTo(word);
  }
}
