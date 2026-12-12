// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.browser;

import org.junit.platform.suite.api.IncludeClassNamePatterns;
import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;

@Suite
@SelectPackages("dev.groknull.kludgeworks.eu.legislation.viewer.browser")
@IncludeClassNamePatterns(".*BrowserTests")
class BrowserSuite {}
