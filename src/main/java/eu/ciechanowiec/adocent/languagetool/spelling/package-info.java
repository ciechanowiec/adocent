/**
 * Words that LanguageTool's spelling and abbreviation rules mistake for misspellings because of how they
 * are written.
 *
 * <p>An acronym, a classification code, a unit symbol after a number, a word with raised or lowered
 * characters, and a prefix whose hyphen stands for a shared ending are notation rather than misspelled
 * words. Each type here recognizes one such word in the sentence as written and tells the check to drop an
 * objection that lies on it, while every other word keeps its spelling check.
 */
@NullMarked
package eu.ciechanowiec.adocent.languagetool.spelling;

import org.jspecify.annotations.NullMarked;
