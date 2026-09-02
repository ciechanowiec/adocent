/**
 * One lint run, from the rules a document is checked with to the findings that survive suppression.
 *
 * <p>This is where the parts other packages produce are put in the one order the specification
 * fixes. The custom rules are already compiled, the configuration is already validated and the
 * document is already parsed, so what is decided here is which rules run, what they raise, and which
 * of what they raised an author has recorded as accepted.
 */
@NullMarked
package eu.ciechanowiec.adocent.lint;

import org.jspecify.annotations.NullMarked;
