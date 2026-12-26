/**
 * One document as every prose rule reads it: the body prose the parse found, masked down to the wording
 * its author wrote for a reader and kept at the line and column it was written at, and each ordinary
 * footnote read as a paragraph of body prose is read.
 *
 * <p>Building that view once is what keeps every prose rule reading the same words, and what keeps a label
 * the parse already knows about, such as the {@code NOTE} of an inline admonition or the marker of a list
 * item, out of the text every one of them matches against.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.prose.reading;

import org.jspecify.annotations.NullMarked;
