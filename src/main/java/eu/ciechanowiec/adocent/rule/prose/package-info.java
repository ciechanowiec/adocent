/**
 * The built-in rules that read the wording rather than the notation carrying it.
 *
 * <p>The rules are grouped by what they judge in the wording: filler, the punctuation and shape of a
 * sentence, precision, voice, and the constructions a grammar model reads. This package hands them out
 * together, each read only outside the exact names a document declares, so nothing outside the group names
 * a rule class.
 *
 * <p>Every rule of the group is one class, and the catalog resource rather than the class says what the
 * rule is called, which languages it applies to and how severe it is.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.prose;

import org.jspecify.annotations.NullMarked;
