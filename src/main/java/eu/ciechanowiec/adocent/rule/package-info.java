/**
 * The built-in rules, the contract each of them meets, and the rule set one run establishes.
 *
 * <p>Every rule of the eleven closed groups lives in a subpackage of its group and is run through the
 * contract declared here. The rule set gathers what a run has to know about a project repository
 * before it can name a rule: the repository, the effective registry, and the validated configuration.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule;

import org.jspecify.annotations.NullMarked;
