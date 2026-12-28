// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class PmdCliTest {

  @Test
  void resolvesCommaSeparatedSymlinksWithinWorkspace(@TempDir Path temp) throws IOException {
    var workspace = Files.createDirectories(temp.resolve("workspace"));
    var realA = writeFile(workspace.resolve("a/Foo.java"), "class Foo {}");
    var realB = writeFile(workspace.resolve("b/Bar.java"), "class Bar {}");
    var runfiles = Files.createDirectories(temp.resolve("runfiles"));
    symlinkRelative(runfiles, "a/Foo.java", realA);
    symlinkRelative(runfiles, "b/Bar.java", realB);

    var fileList = temp.resolve("srcs.txt");
    Files.writeString(fileList, "a/Foo.java,b/Bar.java", StandardCharsets.UTF_8);
    var outTmp = Files.createDirectories(temp.resolve("tmp"));

    var rewrittenArgs =
        PmdCli.rewriteArgs(
            new String[] {"check", "--file-list", fileList.toString(), "-f", "text"},
            runfiles,
            outTmp,
            List.of(workspace));

    assertThat(rewrittenArgs).hasSize(5);
    assertThat(rewrittenArgs.getFirst()).isEqualTo("check");
    assertThat(rewrittenArgs.get(1)).isEqualTo("--file-list");
    assertThat(rewrittenArgs.get(3)).isEqualTo("-f");
    assertThat(rewrittenArgs.get(4)).isEqualTo("text");
    assertThat(Files.readAllLines(Path.of(rewrittenArgs.get(2))))
        .containsExactly(realA.toRealPath().toString(), realB.toRealPath().toString());
  }

  @Test
  void resolvesNewlineSeparatedSymlinksAndEqualsFlag(@TempDir Path temp) throws IOException {
    var bazelOut = Files.createDirectories(temp.resolve("bazel-out/bin"));
    var realA = writeFile(bazelOut.resolve("Gen.java"), "class Gen {}");
    var runfiles = Files.createDirectories(temp.resolve("runfiles"));
    symlinkRelative(runfiles, "bazel-out/bin/Gen.java", realA);

    var fileList = temp.resolve("cpd.files");
    Files.writeString(fileList, "bazel-out/bin/Gen.java\n\n", StandardCharsets.UTF_8);
    var outTmp = Files.createDirectories(temp.resolve("tmp"));

    var rewrittenArgs =
        PmdCli.rewriteArgs(
            new String[] {"cpd", "--file-list=" + fileList}, runfiles, outTmp, List.of(bazelOut));

    assertThat(rewrittenArgs).hasSize(2);
    assertThat(rewrittenArgs.get(1)).startsWith("--file-list=");
    var rewrittenList = Path.of(rewrittenArgs.get(1).substring("--file-list=".length()));
    assertThat(Files.readAllLines(rewrittenList)).containsExactly(realA.toRealPath().toString());
  }

  @Test
  void derivesBazelOutRootAndRefusesExternalTarget(@TempDir Path temp) throws IOException {
    var bazelOut = Files.createDirectories(temp.resolve("bazel-out/bin"));
    var gen = writeFile(bazelOut.resolve("Gen.java"), "class Gen {}");
    var secret = writeFile(temp.resolve("outside/secret.env"), "SECRET=123");
    symlinkRelative(bazelOut, "secret.env", secret);
    var runfiles = Files.createDirectories(temp.resolve("runfiles"));
    symlinkRelative(runfiles, "bazel-out/bin/Gen.java", gen);
    symlinkRelative(runfiles, "secret.env", bazelOut.resolve("secret.env"));

    var validList = bazelOut.resolve("valid.txt");
    Files.writeString(validList, "bazel-out/bin/Gen.java", StandardCharsets.UTF_8);
    var escapeList = bazelOut.resolve("escape.txt");
    Files.writeString(escapeList, "secret.env", StandardCharsets.UTF_8);
    var outTmp = Files.createDirectories(temp.resolve("tmp"));

    var rewritten =
        PmdCli.rewriteArgs(
            new String[] {"check", "--file-list", validList.toString()},
            runfiles,
            outTmp,
            List.of());
    assertThat(Files.readAllLines(Path.of(rewritten.get(2))))
        .containsExactly(gen.toRealPath().toString());

    assertThatThrownBy(() ->
            PmdCli.rewriteArgs(
                new String[] {"check", "--file-list", escapeList.toString()},
                runfiles,
                outTmp,
                List.of()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("outside workspace and Bazel output tree");
  }

  @Test
  void findsWorkspaceRootByModuleFile(@TempDir Path temp) throws IOException {
    var workspace = Files.createDirectories(temp.resolve("workspace"));
    writeFile(workspace.resolve("MODULE.bazel"), "module(name = \"example\")");
    var marker = writeFile(workspace.resolve("a/b/c/d/pmd.xml"), "<ruleset/>");
    var runfilesMarker = symlinkRelative(temp.resolve("runfiles"), "a/b/c/d/pmd.xml", marker);

    assertThat(PmdCli.findWorkspaceRoot(List.of(temp.resolve("missing"), runfilesMarker)))
        .hasValue(workspace.toRealPath());
  }

  @Test
  void keepsPathWithSpaceInMiddleUnchanged(@TempDir Path temp) throws IOException {
    var workspace = Files.createDirectories(temp.resolve("my project"));
    var realFile = writeFile(workspace.resolve("a/Foo.java"), "class Foo {}");
    var runfiles = Files.createDirectories(temp.resolve("runfiles"));
    symlinkRelative(runfiles, "a/Foo.java", realFile);
    var fileList = temp.resolve("srcs.txt");
    Files.writeString(fileList, "a/Foo.java", StandardCharsets.UTF_8);
    var outTmp = Files.createDirectories(temp.resolve("tmp"));

    var rewrittenList = PmdCli.rewriteFileList(fileList, runfiles, List.of(workspace), outTmp);

    assertThat(Files.readAllLines(rewrittenList)).containsExactly(realFile.toRealPath().toString());
  }

  /** The input of a refusal: the file list, the runfiles and the root that the test gives. */
  record Refusal(Path fileList, Path runfiles, Path root, List<String> message) {}

  @FunctionalInterface
  interface Input {
    Refusal in(Path temp) throws IOException;
  }

  static Stream<Arguments> refusesThroughTheFileList() {
    return Stream.of(
        arguments(
            "a symlink outside the workspace and the Bazel output tree",
            (Input)
                temp -> {
                  var workspace = Files.createDirectories(temp.resolve("workspace"));
                  var secret = writeFile(temp.resolve("outside/secret.env"), "SECRET=123");
                  var link = symlinkRelative(workspace, "secret.env", secret);
                  var runfiles = Files.createDirectories(temp.resolve("runfiles"));
                  symlinkRelative(runfiles, "secret.env", link);
                  return new Refusal(
                      list(temp, "secret.env"),
                      runfiles,
                      workspace,
                      List.of("outside workspace and Bazel output tree"));
                }),
        arguments(
            "a symlink to a different file in the workspace",
            (Input)
                temp -> {
                  var workspace = Files.createDirectories(temp.resolve("workspace"));
                  var envFile = writeFile(workspace.resolve("config/.env"), "SECRET=123");
                  var evilLink = symlinkRelative(workspace, "Evil.java", envFile);
                  var runfiles = Files.createDirectories(temp.resolve("runfiles"));
                  symlinkRelative(runfiles, "Evil.java", evilLink);
                  return new Refusal(
                      list(temp, "Evil.java"), runfiles, workspace, List.of("redirects path"));
                }),
        arguments(
            "an unreadable resolved file",
            (Input)
                temp -> {
                  var workspace = Files.createDirectories(temp.resolve("workspace"));
                  var unreadable = writeFile(workspace.resolve("a/Secret.java"), "class Secret {}");
                  var runfiles = Files.createDirectories(temp.resolve("runfiles"));
                  symlinkRelative(runfiles, "a/Secret.java", unreadable);
                  assumeTrue(unreadable.toFile().setReadable(false));
                  assumeTrue(!Files.isReadable(unreadable));
                  return new Refusal(
                      list(temp, "a/Secret.java"),
                      runfiles,
                      workspace,
                      List.of("Unreadable file", unreadable.toRealPath().toString()));
                }),
        arguments(
            "an empty file list",
            (Input)
                temp ->
                    new Refusal(list(temp, "\n , \n"), temp, temp, List.of("Empty --file-list"))),
        arguments(
            "a resolved path with a comma",
            (Input)
                temp -> {
                  var workspace = Files.createDirectories(temp.resolve("work,space"));
                  var realFile = writeFile(workspace.resolve("a/Foo.java"), "class Foo {}");
                  var runfiles = Files.createDirectories(temp.resolve("runfiles"));
                  symlinkRelative(runfiles, "a/Foo.java", realFile);
                  return new Refusal(
                      list(temp, "a/Foo.java"),
                      runfiles,
                      workspace,
                      List.of("comma", realFile.toRealPath().toString()));
                }),
        arguments(
            "a resolved path with a space at its end",
            (Input)
                temp -> {
                  var workspace = Files.createDirectories(temp.resolve("workspace"));
                  var realFile = writeFile(workspace.resolve("a/Foo.java "), "class Foo {}");
                  var runfiles = Files.createDirectories(temp.resolve("runfiles"));
                  symlinkRelative(runfiles, "a/Foo.java ", realFile);
                  return new Refusal(
                      list(temp, "a/Foo.java \n"),
                      runfiles,
                      workspace,
                      List.of("space at an end", realFile.toRealPath().toString()));
                }));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource
  void refusesThroughTheFileList(String input, Input given, @TempDir Path temp) throws IOException {
    var refusal = given.in(temp);
    var outTmp = Files.createDirectories(temp.resolve("tmp"));

    assertThatThrownBy(() ->
            PmdCli.rewriteFileList(
                refusal.fileList(), refusal.runfiles(), List.of(refusal.root()), outTmp))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContainingAll(refusal.message().toArray(String[]::new));
  }

  private static Path list(Path temp, String content) throws IOException {
    return Files.writeString(temp.resolve("srcs.txt"), content, StandardCharsets.UTF_8);
  }

  private static Path symlinkRelative(Path root, String relativePath, Path target)
      throws IOException {
    var link = root.resolve(relativePath);
    var parent = link.getParent();
    if (parent != null) {
      Files.createDirectories(parent);
    }
    return Files.createSymbolicLink(link, target);
  }

  private static Path writeFile(Path target, String body) throws IOException {
    var parent = target.getParent();
    if (parent != null) {
      Files.createDirectories(parent);
    }
    return Files.writeString(target, body, StandardCharsets.UTF_8);
  }
}
