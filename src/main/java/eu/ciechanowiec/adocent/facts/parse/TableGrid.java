package eu.ciechanowiec.adocent.facts.parse;

import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.List;

/**
 * Actual table width and the cells that supply its column headers.
 *
 * @param columns the native table column count
 * @param headers native header cells with physical grid positions
 * @param span    the table's original source location
 */
public record TableGrid(int columns, List<HeaderCell> headers, SourceSpan span) {

    /**
     * Retains immutable collections from the native parse.
     */
    public TableGrid {
        headers = List.copyOf(headers);
    }
}
