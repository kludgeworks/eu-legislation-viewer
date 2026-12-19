// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Runs PMD and CPD with resolved real source paths so PMD 7.29+ accepts Bazel sandbox inputs.
 *
 * <p>Each path in a {@code --file-list} file is resolved with {@link Path#toRealPath}. It is
 * accepted only if the resolved path ends with the given relative path and stays inside the
 * workspace root or the Bazel output tree. PMD splits file list entries on commas and trims
 * whitespace from both ends, so resolved paths that contain commas, line breaks, or outer spaces
 * are refused. An empty {@code --file-list} fails so PMD and CPD cannot pass without checking any
 * files.
 */
public final class PmdCli {
  private static final String FILE_LIST_FLAG = "--file-list";
  private static final String FILE_LIST_PREFIX = "--file-list=";
  private static final String WORKSPACE_MARKER = "tools/build/pmd.xml";
  private static final String ROOT_FILE = "MODULE.bazel";

  private PmdCli() {}

  /** Resolves {@code --file-list} arguments and invokes {@link net.sourceforge.pmd.cli.PmdCli}. */
  public static void main(String[] args) {
    try {
      var rewritten = rewriteArgs(args, Path.of(""), tempDirectory(), List.of());
      net.sourceforge.pmd.cli.PmdCli.main(rewritten.toArray(String[]::new));
    } catch (IllegalArgumentException | IOException e) {
      System.err.println(e.getMessage());
      System.exit(1);
    }
  }

  static List<String> rewriteArgs(
      String[] args, Path workingDir, Path tempRoot, List<Path> extraAllowedRoots)
      throws IOException {
    var rewritten = new ArrayList<String>(args.length);
    for (int i = 0; i < args.length; i++) {
      var arg = args[i];
      if (FILE_LIST_FLAG.equals(arg)) {
        if (i + 1 >= args.length) {
          throw new IllegalArgumentException("Missing file path after " + FILE_LIST_FLAG);
        }
        var listPath = Path.of(args[++i]);
        rewritten.add(FILE_LIST_FLAG);
        rewritten.add(
            rewriteFileList(
                    listPath,
                    workingDir,
                    allowedRoots(listPath, workingDir, extraAllowedRoots),
                    tempRoot)
                .toString());
      } else if (arg.startsWith(FILE_LIST_PREFIX)) {
        var listPath = Path.of(arg.substring(FILE_LIST_PREFIX.length()));
        rewritten.add(
            FILE_LIST_PREFIX
                + rewriteFileList(
                    listPath,
                    workingDir,
                    allowedRoots(listPath, workingDir, extraAllowedRoots),
                    tempRoot));
      } else {
        rewritten.add(arg);
      }
    }
    return rewritten;
  }

  static Path rewriteFileList(
      Path fileList, Path workingDir, List<Path> allowedRoots, Path tempRoot) throws IOException {
    if (!Files.exists(fileList)) {
      throw new IllegalArgumentException("Missing --file-list file: " + fileList);
    }
    var content = Files.readString(fileList, StandardCharsets.UTF_8);
    var resolvedPaths = new ArrayList<String>();
    for (var token : content.split("[\\r\\n,]+", -1)) {
      if (token.isBlank()) {
        continue;
      }
      var rawPath = Path.of(token);
      var normalized = rawPath.normalize();
      var source = normalized.isAbsolute() ? normalized : workingDir.resolve(normalized);
      if (!Files.exists(source)) {
        throw new IllegalArgumentException("Missing file in --file-list: " + rawPath);
      }
      var resolved = source.toRealPath();
      if (normalized.startsWith("..") || !resolved.endsWith(normalized)) {
        throw new IllegalArgumentException(
            "Refusing symlink that redirects path: " + rawPath + " -> " + resolved);
      }
      if (!isWithinAny(resolved, allowedRoots)) {
        throw new IllegalArgumentException(
            "Refusing path outside workspace and Bazel output tree: "
                + rawPath
                + " -> "
                + resolved);
      }
      if (!Files.isRegularFile(resolved, LinkOption.NOFOLLOW_LINKS)) {
        throw new IllegalArgumentException("Not a regular file: " + resolved);
      }
      if (!Files.isReadable(resolved)) {
        throw new IllegalArgumentException("Unreadable file: " + resolved);
      }
      var resolvedText = resolved.toString();
      if (resolvedText.indexOf(',') >= 0
          || resolvedText.indexOf('\r') >= 0
          || resolvedText.indexOf('\n') >= 0
          || !resolvedText.equals(resolvedText.trim())) {
        throw new IllegalArgumentException(
            "PMD cannot read this path from a file list (it has a comma or a space at an end): "
                + resolvedText);
      }
      resolvedPaths.add(resolvedText);
    }
    if (resolvedPaths.isEmpty()) {
      throw new IllegalArgumentException("Empty --file-list: " + fileList);
    }
    var output = Files.createTempFile(tempRoot, "pmd-file-list-", ".txt");
    output.toFile().deleteOnExit();
    Files.writeString(output, String.join("\n", resolvedPaths) + "\n", StandardCharsets.UTF_8);
    return output;
  }

  private static List<Path> allowedRoots(
      Path fileList, Path workingDir, List<Path> extraAllowedRoots) throws IOException {
    Set<Path> roots = new LinkedHashSet<>();
    for (var extra : extraAllowedRoots) {
      if (Files.exists(extra)) {
        roots.add(extra.toRealPath());
      }
    }
    if (Files.exists(workingDir)) {
      roots.add(workingDir.toRealPath());
    }
    findWorkspaceRoot(defaultMarkerCandidates()).ifPresent(roots::add);
    if (Files.exists(fileList)) {
      findAncestorNamed(fileList.toRealPath(), "bazel-out").ifPresent(roots::add);
    }
    return List.copyOf(roots);
  }

  private static List<Path> defaultMarkerCandidates() {
    var candidates = new ArrayList<Path>();
    candidates.add(Path.of(WORKSPACE_MARKER));
    addRunfilesMarker(candidates, "TEST_SRCDIR");
    addRunfilesMarker(candidates, "RUNFILES_DIR");
    return candidates;
  }

  static Optional<Path> findWorkspaceRoot(List<Path> candidates) throws IOException {
    for (var candidate : candidates) {
      if (Files.exists(candidate)) {
        var resolved = candidate.toRealPath();
        var start = resolved.getParent();
        if (start != null) {
          var root = findAncestorContaining(start, ROOT_FILE);
          if (root.isPresent()) {
            return root;
          }
        }
      }
    }
    return Optional.empty();
  }

  private static void addRunfilesMarker(List<Path> candidates, String envVar) {
    var base = System.getenv(envVar);
    if (base != null && !base.isBlank()) {
      candidates.add(Path.of(base, "_main", WORKSPACE_MARKER));
    }
  }

  private static Optional<Path> findAncestorContaining(Path start, String fileName) {
    for (var current = start; current != null; current = current.getParent()) {
      if (Files.isRegularFile(current.resolve(fileName))) {
        return Optional.of(current);
      }
    }
    return Optional.empty();
  }

  private static Optional<Path> findAncestorNamed(Path path, String name) {
    for (var current = path; current != null; current = current.getParent()) {
      var fileName = current.getFileName();
      if (fileName != null && name.equals(fileName.toString())) {
        return Optional.of(current);
      }
    }
    return Optional.empty();
  }

  private static boolean isWithinAny(Path path, List<Path> roots) {
    for (var root : roots) {
      if (path.startsWith(root)) {
        return true;
      }
    }
    return false;
  }

  private static Path tempDirectory() {
    var testTmp = System.getenv("TEST_TMPDIR");
    var dir =
        testTmp != null && !testTmp.isBlank()
            ? Path.of(testTmp)
            : Path.of(System.getProperty("java.io.tmpdir"));
    try {
      Files.createDirectories(dir);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return dir;
  }
}
