// SPDX-License-Identifier: MIT
class Operand {
  void use(int[] a, int i, boolean x, boolean y) {
    a[i++] = 1;
    if (x = y) { // fires
      a[0] = 2;
    }
  }
}
