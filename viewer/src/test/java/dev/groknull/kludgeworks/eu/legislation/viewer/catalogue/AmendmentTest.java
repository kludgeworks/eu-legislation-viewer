// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment.Role;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AmendmentTest {

  @ParameterizedTest
  @CsvSource({
    "M, AMENDMENT",
    "R, REPLACEMENT",
    "R/PART, REPLACEMENT",
    "J, ADDITION",
    "C, ADDITION",
    "DEL, DELETION",
    "SU, DELETION",
    "A, REPEAL",
    "AP, REPEAL",
    "P, EXTENSION",
    "S, SUSPENSION",
    "SP, SUSPENSION",
    "T, DEFERRAL"
  })
  void mapsCellarCodesToRoles(String code, Role expected) {
    assertThat(Role.of(code)).hasValue(expected);
  }
}
