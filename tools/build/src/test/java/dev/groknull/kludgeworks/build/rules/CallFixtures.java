// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntSupplier;

/**
 * Small classes for {@link RuleCallsTest}: each nested class is one case, and the test scans only
 * its classes. {@link Mark} stands for the viewer's mark, and {@link Marks} for its holder.
 */
final class CallFixtures {
  /** The binary name of this class: each case's classes start with it. */
  static final String NAME = CallFixtures.class.getName();

  private CallFixtures() {}

  /** The rule groups of the cases. */
  enum Group {
    G,
    H
  }

  /** Marks a method that applies a rule. */
  @Retention(RetentionPolicy.RUNTIME)
  @Repeatable(Marks.class)
  @interface Mark {
    Group group();

    String name();

    int revision() default 1;
  }

  /** Holds the marks of a method that applies more than one rule. */
  @Retention(RetentionPolicy.RUNTIME)
  @interface Marks {
    Mark[] value();
  }

  /** A rule method calls a rule method with two marks. */
  static final class Direct {
    private Direct() {}

    @Mark(group = Group.G, name = "caller")
    static int caller(int x) {
      return reached(x) + 1;
    }

    @Mark(group = Group.G, name = "reached")
    @Mark(group = Group.H, name = "also-reached", revision = 2)
    static int reached(int x) {
      return x * 2;
    }
  }

  /** A rule method calls a helper of another type, which calls a rule method. */
  static final class Indirect {
    private Indirect() {}

    @Mark(group = Group.G, name = "caller")
    static int caller(int x) {
      return Helper.help(x);
    }

    @Mark(group = Group.G, name = "reached")
    static int reached(int x) {
      return x * 2;
    }

    static final class Helper {
      private Helper() {}

      static int help(int x) {
        return reached(x + 1);
      }
    }
  }

  /** A rule method makes a lambda whose body calls a rule method. */
  static final class Lambda {
    private Lambda() {}

    @Mark(group = Group.G, name = "caller")
    static int caller(int x) {
      IntSupplier later = () -> reached(x);
      return later.getAsInt();
    }

    @Mark(group = Group.G, name = "reached")
    static int reached(int x) {
      return x * 2;
    }
  }

  /** A rule method gives a method reference to a rule method. */
  static final class Reference {
    private Reference() {}

    @Mark(group = Group.G, name = "caller")
    static List<Integer> caller(List<Integer> xs) {
      return xs.stream().map(Reference::reached).toList();
    }

    @Mark(group = Group.G, name = "reached")
    static int reached(int x) {
      return x * 2;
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

    record Circle(int radius) implements Shape {
      @Override
      public int area() {
        return reached(radius);
      }
    }

    @Mark(group = Group.G, name = "caller")
    static int caller(Shape shape) {
      return shape.area();
    }

    @Mark(group = Group.G, name = "reached")
    static int reached(int x) {
      return 3 * x * x;
    }
  }

  /** A rule method calls a function that it takes: a method without a mark gives it a rule. */
  static final class Parameter {
    private Parameter() {}

    @Mark(group = Group.G, name = "caller")
    static int caller(Function<Integer, Integer> function, int x) {
      return function.apply(x);
    }

    @Mark(group = Group.G, name = "reached")
    static int reached(int x) {
      return x * 2;
    }

    static int wire(int x) {
      return caller(Parameter::reached, x);
    }
  }

  /** Recursion, a cycle that reaches no rule, and a cycle that reaches one. */
  static final class Cycles {
    private Cycles() {}

    @Mark(group = Group.G, name = "recursive")
    static int recursive(int x) {
      return x <= 0 ? 0 : recursive(x - 1) + ping(x);
    }

    static int ping(int x) {
      return x <= 0 ? 0 : pong(x - 1);
    }

    static int pong(int x) {
      return x <= 0 ? 0 : ping(x - 1);
    }

    @Mark(group = Group.G, name = "caller")
    static int caller(int x) {
      return loop(x);
    }

    static int loop(int x) {
      return x <= 0 ? reached(x) : back(x - 1);
    }

    static int back(int x) {
      return loop(x);
    }

    @Mark(group = Group.G, name = "reached")
    static int reached(int x) {
      return x * 2;
    }
  }

  /** A rule method calls a method without a mark that reaches no rule. */
  static final class Alone {
    private Alone() {}

    @Mark(group = Group.G, name = "caller")
    static int caller(int x) {
      return plain(x);
    }

    static int plain(int x) {
      return Math.abs(x);
    }
  }
}
