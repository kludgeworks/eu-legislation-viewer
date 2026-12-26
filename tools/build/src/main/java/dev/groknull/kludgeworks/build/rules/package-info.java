// SPDX-License-Identifier: MIT
/**
 * The business rules on the wiki: each module's rules suite saves its run as Cucumber's messages
 * ({@link RulesMessages}), and {@link RulesWiki} writes a wiki page for each feature, with the
 * result of each example and what changed since the last release.
 *
 * <p>The tools also tie the rules to the code. A rule is a record of the viewer that implements the
 * contract {@code Rule}. A person who writes a rule must know five things:
 *
 * <ol>
 *   <li>Write the {@code Rule:} in the feature. Its name in PascalCase is the name of the record.
 *   <li>The components are the facts, and {@code answer()} gives the answer. A fact that is costly
 *       and that only some paths read is a {@code Supplier}.
 *   <li>If the rule gives no answer for some facts, {@code answer()} returns {@code Optional}.
 *   <li>A rule does not make a different rule and does not call one. The service gives each fact.
 *   <li>Code outside a rule (a domain service or an adapter) makes the rule with {@code new} and
 *       asks {@code answer()}: {@code new TheRule(facts).answer()}.
 * </ol>
 *
 * <p>The exception to the fourth: a metarule, a record with the name of its feature, makes the
 * rules of its feature that a service asks together, and gives one answer. {@link RulesApplied}
 * checks the names and the tie to the features, and {@link RuleCalls} checks the calls.
 */
@NullMarked
package dev.groknull.kludgeworks.build.rules;

import org.jspecify.annotations.NullMarked;
