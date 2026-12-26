// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

/**
 * Gives a controller test, with {@code @WebMvcTest}, the documentation of the API as the app has
 * it: its page, {@link ApiDocs} and the sections of the catalogue. Each other module gives its
 * sections with a configuration of its own.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import({ApiDocsController.class, ApiDocs.class, CatalogueApiDocSections.class})
public class ApiDocsTesting {}
