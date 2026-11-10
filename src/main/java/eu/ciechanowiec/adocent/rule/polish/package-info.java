/**
 * The Polish rules: what a document written in Polish is held to beyond the language-neutral rules.
 *
 * <p>Every rule of the group is declared for Polish alone and stands down against a document written
 * in the other language. Some of them read the author-written wording of the document and object to
 * a word, and others read its headings. Polish is written in an alphabet that reaches past ASCII, so
 * every corpus of the group is matched with the word boundary and the case folding of the whole of
 * Unicode rather than of ASCII alone.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.polish;

import org.jspecify.annotations.NullMarked;
