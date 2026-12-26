/**
 * The tokens of the sentence a LanguageTool match was raised on, as the readings of both languages consult
 * them.
 *
 * <p>A pattern rule reads a stretch of analyzed tokens, and its match marks part of that stretch. The
 * types here recover the stretch and the tokens written before the mark, so that a reading of an English
 * or a Polish construction judges the words around a match without restating how LanguageTool counts them.
 */
@NullMarked
package eu.ciechanowiec.adocent.languagetool.token;

import org.jspecify.annotations.NullMarked;
