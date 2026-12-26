/**
 * The terminology rules: the words a document names things with.
 *
 * <p>Every rule of the group reads the author-written wording of a document and objects to a word
 * rather than to a sentence. Most of them are a corpus and a message, which is all that objecting
 * to a word takes, and the rule about acronyms reads the document as a whole, because whether an
 * acronym may stand on its own depends on what the document said before it.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.terminology;

import org.jspecify.annotations.NullMarked;
