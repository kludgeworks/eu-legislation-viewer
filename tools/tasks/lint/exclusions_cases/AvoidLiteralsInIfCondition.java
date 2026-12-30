// SPDX-License-Identifier: MIT
class Literals {
  void use(int n) {
    if (n == 2) {
      use(1);
    }
    if (n == 7) { // fires
      use(1);
    }
  }
}
