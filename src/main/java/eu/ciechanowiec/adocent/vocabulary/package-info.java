/**
 * The terms a document's spelling rule accepts, and the files those terms are written in.
 *
 * <p>A vocabulary is deliberately not a pattern language. An entry is a literal word, with the one
 * concession that its first letter may be written in either case, so a vocabulary file states what
 * a project spells rather than what a project matches. That is what keeps an entry readable by
 * whoever adds the next one, and it is why anything that looks like a regular expression is refused
 * rather than half-honored.
 *
 * <p>A vocabulary reaches exactly one rule. Membership makes the LanguageTool spelling rule accept
 * a word and changes nothing else adocent checks.
 */
package eu.ciechanowiec.adocent.vocabulary;
