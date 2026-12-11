package eu.ciechanowiec.adocent.facts.parse;

/**
 * An abstract the document marks with the native {@code abstract} style.
 *
 * <p>The style marks either a block, which the parser reads as an open block with that style, or a
 * section, which the parser gives the special section name {@code abstract}. A heading merely titled
 * {@code Abstract} is not marked.
 *
 * @param position the one-based line in the expanded sources where the parser reports the block or
 *                 the section heading
 * @param opening  whether no section heading, paragraph, list or earlier marked abstract comes before
 *                 it in the native document order
 */
public record MarkedAbstract(int position, boolean opening) {
}
