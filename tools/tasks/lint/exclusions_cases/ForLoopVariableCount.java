// SPDX-License-Identifier: MIT
class Loops {
  void use() {
    for (int i = 0, j = 0; i < 9; i++) {}
    for (int i = 0, j = 0, k = 0; i < 9; i++) {} // fires
  }
}
