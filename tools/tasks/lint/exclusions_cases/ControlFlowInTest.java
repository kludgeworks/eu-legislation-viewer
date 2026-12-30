// SPDX-License-Identifier: MIT
import org.junit.jupiter.api.Test;

class ControlFlowInTest {
  @Test
  void checks(boolean ready) {
    if (ready) { // fires
      use(1);
    }
    Runnable fake = () -> {
      if (ready) {
        use(2);
      }
    };
  }

  void use(int n) {}
}
