package eu.ciechanowiec.adocent.facts.parse;

/**
 * Exact expanded occurrence ownership of a paragraph by one native sibling list.
 *
 * @param paragraphPosition the paragraph's one-based expanded line
 * @param paragraphColumn   its one-based source column
 * @param listPosition      the sibling group's one-based expanded line
 * @param listColumn        the first item's marker column, distinguishing groups in neighboring cells
 */
public record ReferenceScope(int paragraphPosition, int paragraphColumn, int listPosition, int listColumn) {
}
