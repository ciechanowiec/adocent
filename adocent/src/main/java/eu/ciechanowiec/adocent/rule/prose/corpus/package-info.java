/**
 * The corpora of wording the JAR carries, and the sweeps that match a corpus against the prose of a
 * document.
 *
 * <p>The corpora are resources rather than literals of a class, because the longest of them runs to
 * several hundred entries and a class holding one could not be read. A sweep pairs a corpus with what a
 * rule says about the wording it finds, or with the wording written in its place, so that most prose rules
 * are a corpus and a sentence about what is wrong with it.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.prose.corpus;

import org.jspecify.annotations.NullMarked;
