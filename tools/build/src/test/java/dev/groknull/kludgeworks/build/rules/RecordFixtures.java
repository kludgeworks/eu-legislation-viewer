// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

/**
 * Small rule records for the tests of the names, the features and the makers of the rules, in
 * {@link RulesAppliedTest} and {@link RuleCallsTest}: each nested class is one case, and a test
 * scans only its classes. {@link Rule} stands for the contract of the viewer: a record that
 * implements it is one rule.
 */
final class RecordFixtures {
  /** The binary name of this class: each case's classes start with it. */
  static final String NAME = RecordFixtures.class.getName();

  private RecordFixtures() {}

  /** A rule: a record of its facts with one answer. */
  interface Rule<A> {
    A answer();
  }

  /** Returns the names that a scan of the case {@code fixture} reads. */
  static RulesApplied.Names names(String fixture) {
    return new RulesApplied.Names(NAME + "$" + fixture, NAME + "$Rule");
  }

  /** Records whose names come from their types. */
  static final class Named {
    private Named() {}

    record TagsElseCellar(String tags) implements Rule<String> {
      @Override
      public String answer() {
        return tags;
      }
    }

    record NotKnownRule(int days) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return days;
      }
    }

    record AYearOfTwoDigits(String typed) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return typed.length();
      }
    }
  }

  /** A class that implements the contract and is not a record. */
  static final class NotARecord {
    private NotARecord() {}

    static final class TagsElseCellar implements Rule<String> {
      @Override
      public String answer() {
        return "tags";
      }
    }
  }

  /** A record whose name no feature has. */
  static final class Unnamed {
    private Unnamed() {}

    record OnlyCorrigenda(boolean corrigendum) implements Rule<Boolean> {
      @Override
      public Boolean answer() {
        return corrigendum;
      }
    }
  }

  /** Two records with one name, in two holders. */
  static final class Twice {
    private Twice() {}

    static final class North {
      private North() {}

      record SpacesAreNoChange(String text) implements Rule<String> {
        @Override
        public String answer() {
          return text.strip();
        }
      }
    }

    static final class South {
      private South() {}

      record SpacesAreNoChange(String text) implements Rule<String> {
        @Override
        public String answer() {
          return text.trim();
        }
      }
    }
  }

  /** A service makes one record. No method makes the other. */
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

    static final class Service {
      private Service() {}

      static int ask(int x) {
        return new Made(x).answer();
      }
    }
  }

  /** A rule method makes a different rule and asks it. */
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
  }

  /** A private method of a record calls a different rule. */
  static final class Private {
    private Private() {}

    record Caller(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return helper() + 1;
      }

      private int helper() {
        return new Helped(x).answer();
      }
    }

    record Helped(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return x;
      }
    }
  }

  /**
   * The rule of the feature "Who made a change" makes a rule of its feature, and a rule of the
   * feature "What counts as a difference". A service makes the rule of the feature.
   */
  static final class OtherFeature {
    private OtherFeature() {}

    record WhoMadeAChange(String text) implements Rule<String> {
      @Override
      public String answer() {
        return new ActsChangedTogether(text).answer() + new SpacesAreNoChange(text).answer();
      }
    }

    record ActsChangedTogether(String text) implements Rule<String> {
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

    static final class Service {
      private Service() {}

      static String ask(String text) {
        return new WhoMadeAChange(text).answer();
      }
    }
  }

  /**
   * A rule of the feature "Who made a change" that is not the rule of the feature makes a rule of
   * its own feature. A service makes the first rule.
   */
  static final class NotTheFeature {
    private NotTheFeature() {}

    record NoActNamed(String text) implements Rule<String> {
      @Override
      public String answer() {
        return new TagsElseCellar(text).answer();
      }
    }

    record TagsElseCellar(String text) implements Rule<String> {
      @Override
      public String answer() {
        return text;
      }
    }

    static final class Service {
      private Service() {}

      static String ask(String text) {
        return new NoActNamed(text).answer();
      }
    }
  }

  /**
   * The rule of the feature "What counts as a difference" makes its rule, but no method makes it.
   */
  static final class NoMaker {
    private NoMaker() {}

    record WhatCountsAsADifference(String text) implements Rule<String> {
      @Override
      public String answer() {
        return new FormOfApostrophesAndQuotes(text).answer();
      }
    }

    record FormOfApostrophesAndQuotes(String text) implements Rule<String> {
      @Override
      public String answer() {
        return text;
      }
    }
  }
}
