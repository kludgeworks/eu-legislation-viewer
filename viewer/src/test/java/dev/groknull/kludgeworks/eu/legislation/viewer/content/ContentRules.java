// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import static io.cucumber.junit.platform.engine.Constants.FILTER_TAGS_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;

/**
 * Runs the business rules that the content module applies: the features in {@code rules/content},
 * with the steps of this package. The run is saved as Cucumber's messages, for the wiki.
 *
 * <p>An example tagged {@code @known-bug} states what the module should do, and a filed bug makes
 * it fail today. This run leaves such examples out. {@code ContentKnownBugs} runs them, and checks
 * that each still fails.
 */
@Suite
@IncludeEngines("cucumber")
@SelectPackages("rules.content")
@ConfigurationParameter(
    key = GLUE_PROPERTY_NAME,
    value =
        "dev.groknull.kludgeworks.eu.legislation.viewer.content,dev.groknull.kludgeworks.eu.legislation.viewer.content.model")
@ConfigurationParameter(key = FILTER_TAGS_PROPERTY_NAME, value = "not @known-bug")
@ConfigurationParameter(
    key = PLUGIN_PROPERTY_NAME,
    value = "dev.groknull.kludgeworks.build.rules.RulesMessages")
class ContentRules {}
