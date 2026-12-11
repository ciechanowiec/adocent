package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.facts.parse.HeaderCell;
import eu.ciechanowiec.adocent.facts.parse.TableGrid;
import java.util.List;
import java.util.Optional;
import org.asciidoctor.ast.Table;

/**
 * Header coverage and its source location from one native table.
 *
 * @param table the existing native table
 * @param spans its outer or independent cell source context
 */
record NativeTable(Table table, NodeSpan spans) {

    TableGrid grid() {
        List<HeaderCell> headers = new TableLayout(this.table()).cells().stream().filter(GridCell::header)
            .map(
                cell -> new HeaderCell(
                    Optional.ofNullable(cell.node().getText()).orElse(""), cell.column(),
                    Math.max(1, cell.node().getColspan())
                )
            ).toList();
        return new TableGrid(
            this.table().getColumns().size(), headers,
            this.spans().source().at(NodeSpan.reportedLine(this.table())).span()
        );
    }
}
