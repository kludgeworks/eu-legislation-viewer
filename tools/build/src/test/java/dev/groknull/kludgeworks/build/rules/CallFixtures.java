// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;

/**
 * Small rule records for the tests of the calls between rules, in {@link RuleCallsTest} and {@link
 * RulesAppliedTest}: each nested class is one case, and the test scans only its classes. {@link
 * Rule} stands for the contract of the viewer. A static method {@code ask} of a case stands for a
 * service that makes the rules.
 */
final class CallFixtures {
  /** The binary name of this class: each case's classes start with it. */
  static final String NAME = CallFixtures.class.getName();

  private CallFixtures() {}

  /** A rule: a record of its facts with one answer. */
  interface Rule<A> {
    A answer();
  }

  /** Returns the names that a scan of the case {@code fixture} reads. */
  static RulesApplied.Names names(String fixture) {
    return new RulesApplied.Names(NAME + "$" + fixture, NAME + "$Rule");
  }

  /** A rule method calls a method of a different rule. */
  static final class Direct {
    private Direct() {}

    record Caller(Direct.Reached reached) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return reached.answer() + 1;
      }
    }

    record Reached(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return x * 2;
      }
    }

    static int ask(int x) {
      return new Direct.Caller(new Direct.Reached(x)).answer();
    }
  }

  /** A rule method calls a helper of another type, which calls a rule method. */
  static final class Indirect {
    private Indirect() {}

    record Caller(Indirect.Reached reached) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return Helper.help(reached);
      }
    }

    record Reached(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return x * 2;
      }
    }

    static final class Helper {
      private Helper() {}

      static int help(Indirect.Reached reached) {
        return reached.answer() + 1;
      }
    }
  }

  /** A rule method makes a lambda whose body calls a rule method. */
  static final class Lambda {
    private Lambda() {}

    record Caller(Lambda.Reached reached) implements Rule<Integer> {
      @Override
      public Integer answer() {
        IntSupplier later = () -> reached.answer();
        return later.getAsInt();
      }
    }

    record Reached(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return x * 2;
      }
    }
  }

  /** A rule method gives a method reference to a rule method. */
  static final class Reference {
    private Reference() {}

    record Caller(List<Integer> xs, Reference.Reached reached) implements Rule<List<Integer>> {
      @Override
      public List<Integer> answer() {
        return xs.stream().map(reached::times).toList();
      }
    }

    record Reached(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return x * 2;
      }

      int times(int y) {
        return x * y;
      }
    }
  }

  /** A rule method calls an interface: one of its two implementations calls a rule method. */
  static final class Interfaces {
    private Interfaces() {}

    interface Shape {
      int area();
    }

    record Square(int side) implements Shape {
      @Override
      public int area() {
        return side * side;
      }
    }

    record Circle(Interfaces.Reached reached) implements Shape {
      @Override
      public int area() {
        return reached.answer();
      }
    }

    record Caller(Shape shape) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return shape.area();
      }
    }

    record Reached(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return 3 * x * x;
      }
    }
  }

  /** A rule method calls a function that it takes: a method outside a rule gives it a rule. */
  static final class Parameter {
    private Parameter() {}

    record Caller(IntUnaryOperator function) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return function.applyAsInt(1);
      }
    }

    record Reached(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return x * 2;
      }
    }

    static int ask() {
      var reached = new Parameter.Reached(2);
      return new Parameter.Caller(y -> reached.answer() * y).answer();
    }
  }

  /** Recursion, a cycle that reaches no rule, and a cycle that reaches one. */
  static final class Cycles {
    private Cycles() {}

    record Recursive(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return x <= 0 ? 0 : new Recursive(x - 1).answer() + ping(x);
      }
    }

    static int ping(int x) {
      return x <= 0 ? 0 : pong(x - 1);
    }

    static int pong(int x) {
      return x <= 0 ? 0 : ping(x - 1);
    }

    record Caller(Cycles.Reached reached, int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return loop(reached, x);
      }
    }

    static int loop(Cycles.Reached reached, int x) {
      return x <= 0 ? reached.answer() : back(reached, x - 1);
    }

    static int back(Cycles.Reached reached, int x) {
      return loop(reached, x);
    }

    record Reached(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return x * 2;
      }
    }
  }

  /** A rule method calls a method outside a rule that reaches no rule. */
  static final class Alone {
    private Alone() {}

    record Caller(int x) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return plain(x);
      }
    }

    static int plain(int x) {
      return Math.abs(x);
    }

    static int ask(int x) {
      return new Alone.Caller(x).answer();
    }
  }

  /**
   * An interface that extends the contract is not a rule. The bridge method of a record calls
   * answer, and is not a second method of the rule.
   */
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

  /**
   * A rule asks a different rule through an interface: the call goes through the bridge of the
   * record to the rule method.
   */
  static final class Generic {
    private Generic() {}

    interface Counted extends Rule<Integer> {}

    record Words(String text) implements Counted {
      @Override
      public Integer answer() {
        return text.split(" ").length;
      }
    }

    record Caller(Counted counted) implements Rule<Integer> {
      @Override
      public Integer answer() {
        return counted.answer() + 1;
      }
    }
  }
}
