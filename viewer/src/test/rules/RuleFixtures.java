// SPDX-License-Identifier: MIT
package rules;

import org.jspecify.annotations.NullMarked;

/**
 * Small rules for the tests of {@link RuleDependencies}: each nested class is one case. {@link
 * Rule} stands for the contract of the viewer. A static method {@code ask} stands for a service.
 */
@NullMarked
final class RuleFixtures {
  private RuleFixtures() {}

  /** A rule: a record of its facts with one answer. */
  interface Rule<A> {
    A answer();
  }

  /** A rule makes a different rule and asks it. */
  static final class Makes {
    private Makes() {}

    record Caller(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return new Called(x).answer() + 1;
      }
    }

    record Called(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return x;
      }
    }

    static int ask(int x) {
      return new Caller(x).answer() + new Called(x).answer();
    }
  }

  /**
   * The metarule of a feature makes a rule of its feature and a rule of a different feature. A
   * service makes the metarule.
   */
  static final class Metarule {
    private Metarule() {}

    record WhoMadeAChange(String text) implements Rule<String> {
      @Override
      public String answer() {
        return new TagsElseCellar(text).answer() + new SpacesAreNoChange(text).answer();
      }
    }

    record TagsElseCellar(String text) implements Rule<String> {
      @Override
      public String answer() {
        return text;
      }
    }

    record SpacesAreNoChange(String text) implements Rule<String> {
      @Override
      public String answer() {
        return text.strip();
      }
    }

    static String ask(String text) {
      return new WhoMadeAChange(text).answer();
    }
  }

  /** A service makes one rule. No class makes the other. */
  static final class Unmade {
    private Unmade() {}

    record Made(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return x;
      }
    }

    record Lonely(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return x;
      }
    }

    static int ask(int x) {
      return new Made(x).answer();
    }
  }
}
