// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Reads the string literals of a Java or Kotlin source. It reads the text and not the classes,
 * because the compiler copies a constant into the class that uses it.
 */
final class SourceLiterals {
  /** A text block, a string, a character or a comment: a quote in one of them starts no other. */
  private static final Pattern TOKEN =
      Pattern.compile(
          "\"\"\"(?s:.*?)\"\"\"|\"(?:[^\"\\\\\\n]|\\\\.)*+\"|'(?:[^'\\\\\\n]|\\\\.)++'|//[^\\n]*|/\\*(?s:.*?)\\*/");

  /** A string on one line. */
  private static final Pattern STRING = Pattern.compile("\"(?!\"\")[^\\n]*\"");

  private static final Pattern CALLED = Pattern.compile("([\\w.]*)(?:<\\w+>)?$");
  private static final Pattern CASE_LABEL = Pattern.compile("\\bcase\\b[^>;{]*$");
  private static final Pattern COMPARED_AFTER =
      Pattern.compile("^(?:\\.equals\\([\\w.()]*?| [!=]= [\\w.()]*?)\\bname\\(\\)");
  private static final Pattern COMPARED_BEFORE = Pattern.compile("\\bname\\(\\) [!=]= $");

  /** How much of the source around a literal can say that it is compared. */
  private static final int NEAR = 100;

  private SourceLiterals() {}

  /**
   * A string literal.
   *
   * @param file the name of its file
   * @param line its line, from 1
   * @param value its text, without the quotes
   * @param call the method or the constructor that it is an argument of, for example {@code
   *     Set.of}. Empty if there is none.
   * @param isCaseLabel whether it is a label of a {@code case}
   * @param isComparedWithName whether it is compared with a {@code name()}
   */
  record Literal(
      String file,
      int line,
      String value,
      String call,
      boolean isCaseLabel,
      boolean isComparedWithName) {

    /** Returns its file and its text, which name it in a list of exceptions. */
    String key() {
      return file + " " + value;
    }

    @Override
    public String toString() {
      return file + ":" + line + " \"" + value + "\"";
    }
  }

  /** Returns the string literals of {@code source}, the text of {@code path}, in order. */
  static List<Literal> of(Path path, String source) {
    var code = TOKEN.matcher(source).replaceAll(SourceLiterals::blank);
    return TOKEN
        .matcher(source)
        .results()
        .filter(token -> STRING.matcher(token.group()).matches())
        .map(token -> literal(path, source, code, token))
        .toList();
  }

  private static Literal literal(Path path, String source, String code, MatchResult token) {
    var before = code.substring(0, token.start());
    var after = code.substring(token.end(), Math.min(code.length(), token.end() + NEAR));
    var near = end(before);
    return new Literal(
        String.valueOf(path.getFileName()),
        (int) source.substring(0, token.start()).lines().count(),
        token.group().substring(1, token.group().length() - 1),
        call(before),
        CASE_LABEL.matcher(near).find(),
        COMPARED_AFTER.matcher(after).find() || COMPARED_BEFORE.matcher(near).find());
  }

  /** Returns the call whose arguments are open at the end of {@code before}. */
  private static String call(String before) {
    var depth = 0;
    for (var at = before.length() - 1; at >= 0; at--) {
      switch (before.charAt(at)) {
        case ')' -> depth++;
        case '(' -> {
          if (depth == 0) {
            return called(before.substring(0, at));
          }
          depth--;
        }
        case '{', '}', ';' -> {
          return "";
        }
        default -> {
          // The rest of an argument
        }
      }
    }
    return "";
  }

  /** Returns the method or the constructor at the end of {@code before}, such as {@code Set.of}. */
  private static String called(String before) {
    var called = CALLED.matcher(end(before));
    return called.find() ? called.group(1) : "";
  }

  private static String end(String before) {
    return before.substring(Math.max(0, before.length() - NEAR));
  }

  /** Blanks a literal or a comment, so that a bracket in it is not a bracket of the code. */
  private static String blank(MatchResult token) {
    return token.group().replaceAll("[^\\n]", token.group().startsWith("\"") ? "_" : " ");
  }
}
