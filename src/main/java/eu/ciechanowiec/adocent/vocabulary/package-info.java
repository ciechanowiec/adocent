/**
 * The terms a document's spelling rule accepts, and the files those terms are written in.
 *
 * <p>A vocabulary is deliberately not a pattern language. An entry is a literal word, with the one
 * concession that its first letter may be written in either case, so a vocabulary file states what
 * a project spells rather than what a project matches. That is what keeps an entry readable by
 * whoever adds the next one, and it is why anything that looks like a regular expression is refused
 * rather than half-honored.
 *
 * <p>Single-word membership reaches the LanguageTool spelling rule and the built-in case rules.
 * Complete multiword names reach spelling and the built-in prose rules only inside the exact name.
 * An exact article-and-name phrase additionally reaches only LanguageTool's article-choice rule.
 */
@NullMarked
package eu.ciechanowiec.adocent.vocabulary;

import org.jspecify.annotations.NullMarked;
