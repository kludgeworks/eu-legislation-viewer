// SPDX-License-Identifier: MIT
package dev.kludgeworks.build.modulith;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import javax.tools.ToolProvider;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Compiles small modules and tests which of their types the jar for other modules has. */
@NullMarked
class ModulithApiTest {
  @TempDir private Path folder;

  @Test
  void theBasePackageIsExposedWithItsNestedTypes() throws IOException {
    source("shop/Order.java", "package shop; public class Order { public static class Line {} }");
    source("shop/model/Stock.java", "package shop.model; public class Stock {}");

    assertThat(copy()).isEmpty();
    assertThat(exposed()).containsExactlyInAnyOrder("shop/Order.class", "shop/Order$Line.class");
  }

  @Test
  void aPackageWithANamedInterfaceIsExposed() throws IOException {
    source(
        "shop/api/package-info.java",
        "@org.springframework.modulith.NamedInterface(\"api\") package shop.api;");
    source("shop/api/Price.java", "package shop.api; public class Price {}");
    source("shop/api/sub/Tax.java", "package shop.api.sub; public class Tax {}");
    source("shop/model/Stock.java", "package shop.model; public class Stock {}");

    assertThat(copy()).isEmpty();
    assertThat(exposed())
        .contains("shop/api/Price.class")
        .doesNotContain("shop/api/sub/Tax.class", "shop/model/Stock.class");
  }

  @Test
  void anInternalExceptionIsAProblem() throws IOException {
    source(
        "shop/Order.java",
        "package shop; public class Order { public void pay() throws shop.model.Refused {} }");
    source(
        "shop/model/Refused.java", "package shop.model; public class Refused extends Exception {}");

    assertThat(copy()).containsExactly("shop.Order shows shop.model.Refused");
  }

  @Test
  void aTypeWithANamedInterfaceIsExposedWithItsNestedTypes() throws IOException {
    source(
        "shop/model/Stock.java",
        "package shop.model; @org.springframework.modulith.NamedInterface(\"stock\")"
            + " public class Stock { public static class Shelf {} }");
    source("shop/model/Hidden.java", "package shop.model; public class Hidden {}");

    assertThat(copy()).isEmpty();
    assertThat(exposed())
        .containsExactlyInAnyOrder("shop/model/Stock.class", "shop/model/Stock$Shelf.class");
  }

  @Test
  void anOpenModuleExposesAllTypes() throws IOException {
    source(
        "shop/package-info.java",
        "@org.springframework.modulith.ApplicationModule(type ="
            + " org.springframework.modulith.ApplicationModule.Type.OPEN) package shop;");
    source("shop/model/Stock.java", "package shop.model; public class Stock {}");

    assertThat(copy()).isEmpty();
    assertThat(exposed()).contains("shop/model/Stock.class");
  }

  @Test
  void anExposedSignatureWithAnInternalTypeIsAProblem() throws IOException {
    source(
        "shop/Order.java",
        "package shop; public class Order {"
            + " public java.util.List<shop.model.Stock> stock() { return null; }"
            + " shop.model.Hidden hidden; }");
    source("shop/model/Stock.java", "package shop.model; public class Stock {}");
    source("shop/model/Hidden.java", "package shop.model; public class Hidden {}");

    assertThat(copy()).containsExactly("shop.Order shows shop.model.Stock");
    assertThat(folder.resolve("api.jar")).doesNotExist();
  }

  @Test
  void theNamesOfKotlinsTopLevelFunctionsAreKept() throws IOException {
    source("shop/Order.java", "package shop; public class Order {}");
    Files.createDirectories(folder.resolve("classes/META-INF"));
    Files.writeString(folder.resolve("classes/META-INF/shop.kotlin_module"), "names");

    assertThat(copy()).isEmpty();
    assertThat(exposed()).contains("META-INF/shop.kotlin_module");
  }

  @Test
  void aClassAtTheRootOfTheJarIsLeftOut() throws IOException {
    source("module-info.java", "module shop {}");
    source("shop/Order.java", "package shop; public class Order {}");

    assertThat(copy()).isEmpty();
    assertThat(exposed()).containsExactly("shop/Order.class");
  }

  private final List<String> sources = new ArrayList<>();

  private void source(String name, String text) throws IOException {
    var file = folder.resolve("src").resolve(name);
    Files.createDirectories(Objects.requireNonNull(file.getParent()));
    Files.writeString(file, text);
    sources.add(file.toString());
  }

  private Set<String> copy() throws IOException {
    var classes = folder.resolve("classes");
    var options =
        List.of("-proc:none", "-cp", System.getProperty("java.class.path"), "-d", "" + classes);
    var arguments = new ArrayList<>(options);
    arguments.addAll(sources);
    var compiler = ToolProvider.getSystemJavaCompiler();
    assertThat(compiler.run(null, null, null, arguments.toArray(String[]::new))).isZero();
    var headers = folder.resolve("headers.jar");
    try (var jar = new JarOutputStream(Files.newOutputStream(headers));
        var files = Files.walk(classes)) {
      for (var file : files.filter(Files::isRegularFile).toList()) {
        jar.putNextEntry(new JarEntry(classes.relativize(file).toString()));
        jar.write(Files.readAllBytes(file));
      }
    }
    return ModulithApi.copy(headers, folder.resolve("api.jar"), "//shop", "shop");
  }

  private List<String> exposed() throws IOException {
    try (var jar = new JarFile(folder.resolve("api.jar").toFile())) {
      return jar.stream()
          .map(JarEntry::getName)
          .filter(name -> !JarFile.MANIFEST_NAME.equals(name))
          .toList();
    }
  }
}
