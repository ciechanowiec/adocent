package eu.ciechanowiec.adocent.api;

import java.util.List;

/**
 * Native ownership retained for structural checks, without exposing the parser.
 *
 * @param bodies     direct section and preamble prose groups
 * @param lists      actual ordered and unordered sibling groups
 * @param tables     actual table columns and header spans
 * @param cells      native AsciiDoc cell source contexts
 * @param references full native reference contexts and supplied target facts
 */
public record DocumentStructure(
    List<ProseBody> bodies, List<ListGroup> lists, List<TableGrid> tables, List<MarkupCell> cells,
    ReferenceContext references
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

    /**
     * Preserves construction without the additional reference contexts.
     *
     * @param bodies direct prose bodies
     * @param lists  native sibling groups
     * @param tables native table grids
     * @param cells  native cell contexts
     */
    public DocumentStructure(
        List<ProseBody> bodies, List<ListGroup> lists, List<TableGrid> tables, List<MarkupCell> cells
    ) {
        this(bodies, lists, tables, cells, new ReferenceContext(List.of(), List.of()));
    }
}
