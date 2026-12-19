// SPDX-License-Identifier: MIT
/**
 * Runs the viewer locally and gives the tests their containers: the store and Valkey ({@link
 * TestcontainersConfiguration}), and Grafana's OpenTelemetry stack ({@link
 * ObservabilityContainers}). It holds no test library, so {@code bazel run //viewer:dev} does not
 * get one.
 */
@NullMarked
package dev.groknull.kludgeworks.eu.legislation.viewer.dev;

import org.jspecify.annotations.NullMarked;
