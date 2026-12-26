/**
 * Readings of Polish constructions that the upstream Polish grammar rules mistake for errors, and the
 * dictionary features those readings rest on.
 *
 * <p>Each filter here answers one LanguageTool pattern of the Polish rule set, such as counted nouns that
 * share a genitive preposition or a negation whose scope ends before a conjunction, and tells the check to
 * drop a match raised on that construction, while a genuine error stays reported. The Polish notation that
 * the grammar check leaves alone, point references and endings written in parentheses, belongs here too.
 *
 * <p>The filters share the dictionary forms and the predicates that state case, number, gender and person
 * as the Polish dictionary assigns them.
 */
@NullMarked
package eu.ciechanowiec.adocent.languagetool.polish;

import org.jspecify.annotations.NullMarked;
