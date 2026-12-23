// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntSupplier;

/**
 * Small classes for {@link RuleCallsTest} and {@link RulesAppliedTest}: each nested class is one
 * case, and the test scans only its classes. {@link Mark}, {@link Rule}, {@link Order} and {@link
 * Registry} stand for the viewer's mark, its rule contract, Spring's order and the registry.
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

  /** The forms of a rule point. */
  enum Form {
    FIRST,
    FIRST_OR_NONE,
    EACH,
    IN_TURN
  }

  /** Marks the code that applies a rule. */
  @Retention(RetentionPolicy.RUNTIME)
  @interface Mark {
    Group[] group() default {};

    String name() default "";

    Form form() default Form.FIRST;
  }

  /** The place of a class in its point. */
  @Retention(RetentionPolicy.RUNTIME)
  @interface Order {
    int value();
  }

  /** A rule: a condition on facts and an answer. */
  interface Rule<F, A> {
    default boolean supports(F facts) {
      return true;
    }

    A answer(F facts);
  }

  /** The registry of rule points. */
  interface Registry {
    Object get(Object key);
  }

  /** Returns the names that a scan of the case {@code fixture} reads. */
  static RulesApplied.Names names(String fixture) {
    return new RulesApplied.Names(
        NAME + "$" + fixture, NAME + "$Mark", NAME + "$Rule", NAME + "$Order", NAME + "$Registry");
  }

  /** A rule method calls a rule method of another group. */
  static final class Direct {
    private Direct() {}

    @Mark(group = Group.G, name = "caller")
    static final class Caller implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return new Direct.Reached().answer(x) + 1;
      }
    }

    @Mark(group = Group.H, name = "reached")
    static final class Reached implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return x * 2;
      }
    }
  }

  /** A rule method calls a helper of another type, which calls a rule method. */
  static final class Indirect {
    private Indirect() {}

    @Mark(group = Group.G, name = "caller")
    static final class Caller implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return Helper.help(x);
      }
    }

    @Mark(group = Group.G, name = "reached")
    static final class Reached implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return x * 2;
      }
    }

    static final class Helper {
      private Helper() {}

      static int help(int x) {
        return new Indirect.Reached().answer(x + 1);
      }
    }
  }

  /** A rule method makes a lambda whose body calls a rule method. */
  static final class Lambda {
    private Lambda() {}

    @Mark(group = Group.G, name = "caller")
    static final class Caller implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        IntSupplier later = () -> new Lambda.Reached().answer(x);
        return later.getAsInt();
      }
    }

    @Mark(group = Group.G, name = "reached")
    static final class Reached implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return x * 2;
      }
    }
  }

  /** A rule method gives a method reference to a rule method. */
  static final class Reference {
    private Reference() {}

    @Mark(group = Group.G, name = "caller")
    static final class Caller implements Rule<List<Integer>, List<Integer>> {
      @Override
      public List<Integer> answer(List<Integer> xs) {
        return xs.stream().map(new Reference.Reached()::answer).toList();
      }
    }

    @Mark(group = Group.G, name = "reached")
    static final class Reached implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return x * 2;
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

    record Circle(int radius) implements Shape {
      @Override
      public int area() {
        return new Interfaces.Reached().answer(radius);
      }
    }

    @Mark(group = Group.G, name = "caller")
    static final class Caller implements Rule<Shape, Integer> {
      @Override
      public Integer answer(Shape shape) {
        return shape.area();
      }
    }

    @Mark(group = Group.G, name = "reached")
    static final class Reached implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return 3 * x * x;
      }
    }
  }

  /** A rule method calls a function that it takes: a method without a mark gives it a rule. */
  static final class Parameter {
    private Parameter() {}

    @Mark(group = Group.G, name = "caller")
    static final class Caller implements Rule<Function<Integer, Integer>, Integer> {
      @Override
      public Integer answer(Function<Integer, Integer> function) {
        return function.apply(1);
      }
    }

    @Mark(group = Group.G, name = "reached")
    static final class Reached implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return x * 2;
      }
    }

    static int wire() {
      return new Parameter.Caller().answer(new Parameter.Reached()::answer);
    }
  }

  /** Recursion, a cycle that reaches no rule, and a cycle that reaches one. */
  static final class Cycles {
    private Cycles() {}

    @Mark(group = Group.G, name = "recursive")
    static final class Recursive implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return x <= 0 ? 0 : answer(x - 1) + ping(x);
      }
    }

    static int ping(int x) {
      return x <= 0 ? 0 : pong(x - 1);
    }

    static int pong(int x) {
      return x <= 0 ? 0 : ping(x - 1);
    }

    @Mark(group = Group.G, name = "caller")
    static final class Caller implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return loop(x);
      }
    }

    static int loop(int x) {
      return x <= 0 ? new Cycles.Reached().answer(x) : back(x - 1);
    }

    static int back(int x) {
      return loop(x);
    }

    @Mark(group = Group.G, name = "reached")
    static final class Reached implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return x * 2;
      }
    }
  }

  /** A rule method calls a method without a mark that reaches no rule. */
  static final class Alone {
    private Alone() {}

    @Mark(group = Group.G, name = "caller")
    static final class Caller implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return plain(x);
      }
    }

    static int plain(int x) {
      return Math.abs(x);
    }
  }

  /** A mark on a class that is not a rule. */
  static final class Outside {
    private Outside() {}

    @Mark(group = Group.G, name = "outside")
    static final class Plain {}
  }

  /** A point of two classes with one number, and a class with no number. */
  static final class RepeatedOrder {
    private RepeatedOrder() {}

    @Mark(group = Group.G, name = "repeated")
    interface Repeated extends Rule<Integer, Integer> {}

    @Order(10)
    static final class Small implements Repeated {
      @Override
      public boolean supports(Integer x) {
        return x < 10;
      }

      @Override
      public Integer answer(Integer x) {
        return 1;
      }
    }

    static final class Middle implements Repeated {
      @Override
      public boolean supports(Integer x) {
        return x < 20;
      }

      @Override
      public Integer answer(Integer x) {
        return 2;
      }
    }

    @Order(10)
    static final class Other implements Repeated {
      @Override
      public Integer answer(Integer x) {
        return 3;
      }
    }
  }

  /** A FIRST point whose classes all declare supports, and so it has no default. */
  static final class NoDefault {
    private NoDefault() {}

    @Mark(group = Group.G, name = "no-default")
    interface Chosen extends Rule<Integer, Integer> {}

    @Order(10)
    static final class Small implements Chosen {
      @Override
      public boolean supports(Integer x) {
        return x < 10;
      }

      @Override
      public Integer answer(Integer x) {
        return 1;
      }
    }

    @Order(20)
    static final class Large implements Chosen {
      @Override
      public boolean supports(Integer x) {
        return x >= 10;
      }

      @Override
      public Integer answer(Integer x) {
        return 2;
      }
    }
  }

  /** A FIRST point whose default is not last, and a FIRST_OR_NONE point with a default. */
  static final class EarlyDefault {
    private EarlyDefault() {}

    @Mark(group = Group.G, name = "early")
    interface Early extends Rule<Integer, Integer> {}

    @Order(10)
    static final class Other implements Early {
      @Override
      public Integer answer(Integer x) {
        return 1;
      }
    }

    @Order(20)
    static final class Small implements Early {
      @Override
      public boolean supports(Integer x) {
        return x < 10;
      }

      @Override
      public Integer answer(Integer x) {
        return 2;
      }
    }

    @Mark(group = Group.G, name = "optional", form = Form.FIRST_OR_NONE)
    interface Optional extends Rule<Integer, Integer> {}

    static final class Always implements Optional {
      @Override
      public Integer answer(Integer x) {
        return 3;
      }
    }
  }

  /**
   * Two FIRST_OR_NONE classes that are each their own point: one declares no supports, and one
   * does.
   */
  static final class OwnPoint {
    private OwnPoint() {}

    @Mark(group = Group.G, name = "always", form = Form.FIRST_OR_NONE)
    static final class Always implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return x;
      }
    }

    @Mark(group = Group.G, name = "sometimes", form = Form.FIRST_OR_NONE)
    static final class Sometimes implements Rule<Integer, Integer> {
      @Override
      public boolean supports(Integer x) {
        return x > 0;
      }

      @Override
      public Integer answer(Integer x) {
        return x;
      }
    }
  }

  /** A rule class with no name, and one with two groups on one level. */
  static final class NoName {
    private NoName() {}

    @Mark(group = Group.G)
    static final class Alone implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return x;
      }
    }

    @Mark(group = Group.G, name = "left")
    interface Left extends Rule<Integer, Integer> {}

    @Mark(group = Group.H, name = "left")
    interface Right extends Rule<Integer, Integer> {}

    static final class Both implements Left, Right {
      @Override
      public Integer answer(Integer x) {
        return x;
      }
    }
  }

  /** A rule class whose two nearest interfaces are both marked points. */
  static final class TwoPoints {
    private TwoPoints() {}

    @Mark(group = Group.G, name = "two")
    interface North extends Rule<Integer, Integer> {}

    @Mark(group = Group.G, name = "two")
    interface South extends Rule<Integer, Integer> {}

    static final class Between implements North, South {
      @Override
      public Integer answer(Integer x) {
        return x;
      }
    }
  }

  /** A mark with two groups. */
  static final class ManyGroups {
    private ManyGroups() {}

    @Mark(
        group = {Group.G, Group.H},
        name = "many")
    static final class Wide implements Rule<Integer, Integer> {
      @Override
      public Integer answer(Integer x) {
        return x;
      }
    }
  }

  /** A point of two rules: the group on a class overrides the group on its point. */
  static final class GroupOverride {
    private GroupOverride() {}

    @Mark(group = Group.G)
    interface Shared extends Rule<Integer, Integer> {}

    @Order(10)
    @Mark(group = Group.H, name = "first")
    static final class First implements Shared {
      @Override
      public boolean supports(Integer x) {
        return x < 10;
      }

      @Override
      public Integer answer(Integer x) {
        return 1;
      }
    }

    @Order(20)
    @Mark(name = "second")
    static final class Second implements Shared {
      @Override
      public Integer answer(Integer x) {
        return 2;
      }
    }
  }

  /** The cases of one rule: one case calls the other, which is not a call of a different rule. */
  static final class Cases {
    private Cases() {}

    @Mark(group = Group.G, name = "cases")
    interface Sized extends Rule<Integer, Integer> {}

    @Order(10)
    static final class Below implements Sized {
      @Override
      public boolean supports(Integer x) {
        return x < 10;
      }

      @Override
      public Integer answer(Integer x) {
        return new Above().answer(x) - 1;
      }
    }

    @Order(20)
    static final class Above implements Sized {
      @Override
      public Integer answer(Integer x) {
        return x * 2;
      }
    }
  }

  /** A rule that asks the registry, directly and through a helper. */
  static final class Asks {
    private Asks() {}

    @Mark(group = Group.G, name = "direct")
    static final class Direct implements Rule<Registry, Object> {
      @Override
      public Object answer(Registry registry) {
        return registry.get(1);
      }
    }

    @Mark(group = Group.G, name = "helped")
    static final class Helped implements Rule<Registry, Object> {
      @Override
      public Object answer(Registry registry) {
        return Lookup.look(registry);
      }
    }

    static final class Lookup {
      private Lookup() {}

      static Object look(Registry registry) {
        return registry.get(2);
      }
    }
  }

  /** A generic point: the bridge method of its class calls answer, and is not a second rule. */
  static final class Bridge {
    private Bridge() {}

    @Mark(group = Group.G, name = "bridge")
    interface Measured extends Rule<String, Integer> {}

    static final class Length implements Measured {
      @Override
      public Integer answer(String text) {
        return text.length();
      }
    }
  }

  /**
   * A rule of a different name that asks a generic point for its answer: the call goes through the
   * bridge of the class to the rule method.
   */
  static final class Generic {
    private Generic() {}

    @Mark(group = Group.G, name = "counted")
    interface Counted extends Rule<String, Integer> {}

    static final class Words implements Counted {
      @Override
      public Integer answer(String text) {
        return text.split(" ").length;
      }
    }

    @Mark(group = Group.G, name = "caller")
    static final class Caller implements Rule<String, Integer> {
      private final Counted counted = new Words();

      @Override
      public Integer answer(String text) {
        return counted.answer(text) + 1;
      }
    }
  }
}
