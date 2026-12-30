// SPDX-License-Identifier: MIT
class Reassign {
  void use(int[] a) {
    for (int i = 0; i < a.length; i++) {
      if (a[i] == 0) {
        i++;
      }
    }
    for (int value : a) {
      value = 1; // fires
    }
  }
}
