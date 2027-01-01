// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ModificationTest {
  @ParameterizedTest
  @EnumSource
  void readsAndWritesEachModificationOfTheSchema(AttributeValues.Modification modification) {
    var word = modification.value();

    assertThat(Modification.of(word).word()).isEqualTo(word);
  }
}
