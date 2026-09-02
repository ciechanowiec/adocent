/**
 * The built-in rules that read the AsciiDoc syntax carrying the prose.
 *
 * <p>A markup rule is about the notation rather than the wording: the anchors a reference resolves
 * against, the shape of a footnote, which inline mark carries which role, the text that stands in
 * for a link or an image, and the blocks and characters the source is written with. The notation is
 * exactly what the author-written wording view blanks out, so most of these rules read the retained
 * source lines themselves, and only the rules that judge wording read the masked view.
 *
 * <p>Every rule of the group is one class, and the catalog resource rather than the class says what
 * the rule is called, which languages it applies to and how severe it is. Nothing outside this
 * package names any of the classes: the group hands out its checks together.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.markup;

import org.jspecify.annotations.NullMarked;
