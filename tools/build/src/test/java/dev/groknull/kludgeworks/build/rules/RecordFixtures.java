// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

/**
 * Small rule records for the tests of the names and the features of the rules, in {@link
 * RulesAppliedTest}: each nested class is one case, and a test scans only its classes. {@link Rule}
 * stands for the contract of the viewer: a record that implements it is one rule.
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

  /** A record that implements an interface that extends the contract. */
  static final class Bridge {
    private Bridge() {}

    interface Measured extends Rule<Integer> {}

    record Length(String text) implements Measured {
      @Override
      public Integer answer() {
        return text.length();
      }
    }
  }
}
