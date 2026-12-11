/**
 * Readings of English constructions that the upstream English grammar rules mistake for errors.
 *
 * <p>Each type here answers one LanguageTool pattern of the English rule set. It recognizes a construction
 * the pattern misreads, such as a participle that modifies the noun after it or a plural noun that heads a
 * subject, and tells the check to drop a match raised on that construction, while a genuine error at the
 * same boundary stays reported. The types form a unit because each judges a match by the sentence
 * LanguageTool analyzed and by nothing else of the document.
 */
@NullMarked
package eu.ciechanowiec.adocent.languagetool.english;

import org.jspecify.annotations.NullMarked;
