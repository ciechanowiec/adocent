/**
 * The built-in rules that read the wording rather than the notation carrying it.
 *
 * <p>A prose rule is about sentences, so all of them read one view of the document: the body prose
 * the parse found, masked down to the wording its author wrote for a reader. Building that view once
 * is what keeps thirty-eight rules reading the same words, and what keeps a label the parse already
 * knows about, such as the {@code NOTE} of an inline admonition or the marker of a list item, out of
 * the text every one of them matches against.
 *
 * <p>Most of the rules are a corpus of wording and a sentence about what is wrong with it. The
 * corpora are resources the JAR carries rather than literals of a class, because the longest of them
 * runs to several hundred entries and a class holding one could not be read.
 *
 * <p>Every rule of the group is one class, and the catalog resource rather than the class says what
 * the rule is called, which languages it applies to and how severe it is. Nothing outside this
 * package names any of the classes: the group hands out its checks together.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.prose;

import org.jspecify.annotations.NullMarked;
