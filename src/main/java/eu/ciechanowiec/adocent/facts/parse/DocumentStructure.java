package eu.ciechanowiec.adocent.facts.parse;

import java.util.List;

/**
 * Native ownership retained for structural checks, without exposing the parser.
 *
 * @param bodies           direct section and preamble prose groups
 * @param lists            actual ordered and unordered sibling groups
 * @param tables           actual table columns and header spans
 * @param cells            native AsciiDoc cell source contexts
 * @param references       full native reference contexts and supplied target facts
 * @param anchors          standalone anchors attached to native tables, figures and titled verbatim blocks
 * @param descriptionTerms native description-list terms with original delimiter locations
 */
public record DocumentStructure(
    List<ProseBody> bodies, List<ListGroup> lists, List<TableGrid> tables, List<MarkupCell> cells,
    ReferenceContext references, List<BlockAnchor> anchors, List<DescriptionTerm> descriptionTerms
) {

    /**
     * Retains immutable collections from the native parse.
     */
    public DocumentStructure {
        bodies = List.copyOf(bodies);
        lists = List.copyOf(lists);
        tables = List.copyOf(tables);
        cells = List.copyOf(cells);
        anchors = List.copyOf(anchors);
        descriptionTerms = List.copyOf(descriptionTerms);
    }
}
