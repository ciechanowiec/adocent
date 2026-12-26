/**
 * The structure rules about the section tree of a document: how deep its sections nest, how many
 * subsections one section holds, and how many words a section holds against the configured cap and against
 * its siblings.
 *
 * <p>The rules judge a section by where its heading stands in the tree and by the words its body holds,
 * its subsections included.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.structure.section;

import org.jspecify.annotations.NullMarked;
