/**
 * The words of a sentence as the grammar engine tags them, and the rules that read a sentence through that
 * model rather than through a pattern.
 *
 * <p>A tagged word keeps only the parts of speech its sentence context allows. The closed constructions
 * read from tagged words, such as a noun construction whose action has a direct verb or a Polish light
 * verb followed by the noun naming its action, serve the rules of other areas that need a grammatical
 * reading as well.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.prose.grammar;

import org.jspecify.annotations.NullMarked;
