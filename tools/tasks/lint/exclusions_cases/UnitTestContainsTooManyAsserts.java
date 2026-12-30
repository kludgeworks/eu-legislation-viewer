// SPDX-License-Identifier: MIT
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class Asserts {
  @Test
  void ten() {
    assertEquals(0, 0);
    assertEquals(1, 1);
    assertEquals(2, 2);
    assertEquals(3, 3);
    assertEquals(4, 4);
    assertEquals(5, 5);
    assertEquals(6, 6);
    assertEquals(7, 7);
    assertEquals(8, 8);
    assertEquals(9, 9);
  }

  @Test
  void eleven() { // fires
    assertEquals(0, 0);
    assertEquals(1, 1);
    assertEquals(2, 2);
    assertEquals(3, 3);
    assertEquals(4, 4);
    assertEquals(5, 5);
    assertEquals(6, 6);
    assertEquals(7, 7);
    assertEquals(8, 8);
    assertEquals(9, 9);
    assertEquals(10, 10);
  }
}
