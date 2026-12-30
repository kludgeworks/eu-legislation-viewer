// SPDX-License-Identifier: MIT
class AvoidCatchingGenericException {
  void swallows() {
    try {
      swallows();
    } catch (RuntimeException e) { // fires
      e.toString();
    }
  }

  void rethrows() {
    try {
      rethrows();
    } catch (RuntimeException e) {
      throw new IllegalStateException(e);
    }
  }
}
