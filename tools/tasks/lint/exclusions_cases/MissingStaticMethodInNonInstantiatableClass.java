// SPDX-License-Identifier: MIT
class Empty { // fires
  private Empty() {}
}

class MissingStaticMethodInNonInstantiatableClass {
  private MissingStaticMethodInNonInstantiatableClass() {}

  record Name(String value) {}
}
