/**
 * The built-in rules that read how a claim states where it came from.
 *
 * <p>A citation rule is about the apparatus rather than the prose: the footnote that attaches a
 * claim to its sources, the reference, locator and quote inside that footnote, the bibliography
 * entry the reference resolves to, and the closure between the two. The apparatus is written in the
 * notation the author-written wording view blanks out, so these rules read the apparatus from the
 * retained source lines themselves. A claim is author-written prose all the same, so the rules read
 * that part through the column-preserving author-wording view.
 *
 * <p>Every rule of the group is one class, and the catalog resource rather than the class says what
 * the rule is called, which languages it applies to and how severe it is. No rule class is named
 * from outside the package: the group hands out its checks together. The reading of the apparatus is
 * open, because the source rules verify the quotes these citations carry and would otherwise scan
 * the same footnotes a second way.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.citation;

import org.jspecify.annotations.NullMarked;
