/**
 * The inference signals a claim can state and its quoted evidence can support: counts, universal and
 * superlative scope, ability statements, amounts of money, and court names.
 *
 * <p>Each reading finds the signals of one language in a stretch of text and keeps the position each was
 * found at, so a citation rule can compare what a claim states with what its quotes state and name the
 * place where the claim reaches further. The readings know nothing of footnotes or the bibliography, which
 * is why the citation rules depend on them and never the reverse.
 *
 * <p>A number written wholly in words is handed out as well, read with the same cardinal lexicon, so that
 * a rule outside the group can compare a number repeated in words with the digits it repeats.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.citation.signal;

import org.jspecify.annotations.NullMarked;
