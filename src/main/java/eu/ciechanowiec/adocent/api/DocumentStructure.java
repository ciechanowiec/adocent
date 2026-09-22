package eu.ciechanowiec.adocent.api;

import java.util.List;

/**
 * Native ownership retained for structural checks, without exposing the parser.
 *
 * @param bodies direct section and preamble prose groups
 * @param lists  actual ordered and unordered sibling groups
 * @param tables actual table columns and header spans
 * @param cells  native AsciiDoc cell source contexts
 */
public record DocumentStructure(
    List<ProseBody> bodies, List<ListGroup> lists, List<TableGrid> tables, List<MarkupCell> cells
) {

    /**
     * Retains immutable collections from the native parse.
     */
    public DocumentStructure {
        bodies = List.copyOf(bodies);
        lists = List.copyOf(lists);
        tables = List.copyOf(tables);
        cells = List.copyOf(cells);
    }
}
