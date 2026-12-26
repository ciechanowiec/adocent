/**
 * The structure rules about lists, the paragraphs around them, and the blocks attached to them: how a list
 * item is marked and continued, how numbered paragraphs and the introduction before them are written, how
 * deep numbering runs, and whether a table carries a header over every column.
 *
 * <p>The rules read actual native list groups, each with its own parent and cell, rather than lines that
 * merely look like list items. The ends of list items are handed out as well, with what the fragment-list
 * rule makes of them, so that a rule about punctuation can leave an item's end to it.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.structure.list;

import org.jspecify.annotations.NullMarked;
