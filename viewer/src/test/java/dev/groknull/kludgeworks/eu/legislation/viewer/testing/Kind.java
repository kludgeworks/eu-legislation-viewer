// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.testing;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.AliasFor;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.TestPropertySource;

/**
 * The annotations of the kinds of test that start Spring, each with the setup of its kind. They are
 * nested because a file with the name of a kind would be a test of that run, a class cannot import
 * an annotation with its own name, and one file shows what each kind starts.
 */
public final class Kind {

  /** The build of the search index at the start asks Cellar: a test that needs it turns it on. */
  public static final String NO_SEARCH_BUILD_AT_START =
      "viewer.catalogue.search.start-when-empty=false";

  private Kind() {}

  /** Tests one use case through the API of its module, with Postgres and Valkey in containers. */
  @Target(ElementType.TYPE)
  @Retention(RetentionPolicy.RUNTIME)
  @Documented
  @TestPropertySource(properties = NO_SEARCH_BUILD_AT_START)
  @ApplicationModuleTest(mode = ApplicationModuleTest.BootstrapMode.ALL_DEPENDENCIES)
  @Import(TestcontainersConfiguration.class)
  public @interface ModuleIT {
    @AliasFor(annotation = ApplicationModuleTest.class, attribute = "webEnvironment")
    SpringBootTest.WebEnvironment webEnvironment() default SpringBootTest.WebEnvironment.MOCK;
  }

  /** Tests a store or an index of a package infra against the real database. */
  @Target(ElementType.TYPE)
  @Retention(RetentionPolicy.RUNTIME)
  @Documented
  @TestPropertySource(properties = NO_SEARCH_BUILD_AT_START)
  @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
  @Import(TestcontainersConfiguration.class)
  public @interface AdapterIT {}

  /** Tests what HTTP alone shows of its controllers, without a container. */
  @Target(ElementType.TYPE)
  @Retention(RetentionPolicy.RUNTIME)
  @Documented
  @WebMvcTest
  public @interface ControllerIT {
    @AliasFor(annotation = WebMvcTest.class, attribute = "controllers")
    Class<?>[] value() default {};
  }

  /** Tests the API through the whole application and writes the snippets of its documentation. */
  @Target(ElementType.TYPE)
  @Retention(RetentionPolicy.RUNTIME)
  @Documented
  @TestPropertySource(properties = NO_SEARCH_BUILD_AT_START)
  @SpringBootTest
  @AutoConfigureMockMvc
  @Import({TestcontainersConfiguration.class, ApiSnippets.Configuration.class})
  @ExtendWith(ApiSnippets.class)
  public @interface ApiDocumentationIT {}

  /** Tests what only the running application shows, on a real local port with the containers. */
  @Target(ElementType.TYPE)
  @Retention(RetentionPolicy.RUNTIME)
  @Documented
  // Bind to 127.0.0.1, where the test client calls. On the wildcard address, the port that the
  // system picks can be one that another program, such as an IDE, holds on 127.0.0.1.
  @TestPropertySource(properties = NO_SEARCH_BUILD_AT_START)
  @SpringBootTest(
      webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
      properties = "server.address=127.0.0.1")
  @Import(TestcontainersConfiguration.class)
  public @interface ApplicationIT {}
}
