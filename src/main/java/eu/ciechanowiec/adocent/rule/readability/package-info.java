/**
 * The readability rules: how much a reader has to carry through one sentence, paragraph or document.
 *
 * <p>Every rule of the group compares a measurement of the document with a cap the effective
 * configuration resolves, so none of them writes a figure of its own down. What is measured is the
 * author-written wording rather than the sources, which is what keeps a table of figures, a command
 * line or a comment from counting as prose a reader reads through.
 *
 * <p>Two of the rules measure one sentence, two measure one paragraph, and two measure the document
 * as a whole. The seventh measures a run of sentences inside a paragraph. A measurement of the
 * whole document has no one place in the sources, so it is reported against the paragraphs without
 * which the document would come within the cap, which are the passages a writer can change.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.readability;

import org.jspecify.annotations.NullMarked;
