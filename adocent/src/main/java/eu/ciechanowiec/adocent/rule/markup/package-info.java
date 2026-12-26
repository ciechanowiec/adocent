/**
 * The built-in rules that read the AsciiDoc syntax carrying the prose.
 *
 * <p>A markup rule is about the notation rather than the wording: the anchors a reference resolves
 * against, the shape of a footnote, which inline mark carries which role, the text that stands in for a
 * link or an image, and the blocks and characters the source is written with. Each subpackage holds the
 * rules of one such area and hands them out together, and this package gathers the areas into the checks
 * of the whole group.
 *
 * <p>The catalog resource rather than the class says what a rule is called, which languages it applies to
 * and how severe it is.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.markup;

import org.jspecify.annotations.NullMarked;
