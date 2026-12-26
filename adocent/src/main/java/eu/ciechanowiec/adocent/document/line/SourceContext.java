package eu.ciechanowiec.adocent.document.line;

import eu.ciechanowiec.adocent.facts.SourceLine;

/**
 * The existing block and table context of one expanded source occurrence.
 *
 * @param written the original source line
 * @param block   its markup or verbatim role
 * @param inTable whether it stands inside a table
 * @param nested  whether it is a delimiter or stands inside another delimited block
 */
public record SourceContext(SourceLine written, MarkupBlock block, boolean inTable, boolean nested) {

    /**
     * Says whether this occurrence can belong to the document's outer bibliography.
     *
     * @return whether the line is ordinary markup outside a nested block or table
     */
    public boolean outer() {
        return this.block() == MarkupBlock.PROSE && !this.inTable() && !this.nested();
    }
}
