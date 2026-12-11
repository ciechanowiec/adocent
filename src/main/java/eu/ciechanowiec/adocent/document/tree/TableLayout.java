package eu.ciechanowiec.adocent.document.tree;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.asciidoctor.ast.Cell;
import org.asciidoctor.ast.Row;
import org.asciidoctor.ast.Table;

/**
 * The native table's physical columns, accounting for horizontal and vertical spans.
 *
 * @param table the already parsed table
 */
record TableLayout(Table table) {

    /**
     * Places native cells without inferring columns from source separators.
     *
     * @return the cells in native row order
     */
    List<GridCell> cells() {
        List<Row> rows = Stream.of(this.table().getHeader(), this.table().getBody(), this.table().getFooter())
            .flatMap(List::stream).toList();
        int[] occupied = new int[this.table().getColumns().size()];
        List<GridCell> cells = new ArrayList<>();
        for (int index = 0; index < rows.size(); index += 1) {
            cells.addAll(row(rows.get(index), index + 1, index < this.table().getHeader().size(), occupied));
        }
        return List.copyOf(cells);
    }

    private static List<GridCell> row(Row row, int number, boolean header, int... occupied) {
        List<GridCell> cells = new ArrayList<>();
        int cursor = 0;
        for (Cell cell : row.getCells()) {
            int column = IntStream.range(cursor, occupied.length)
                .filter(index -> occupied[index] < number).findFirst().orElse(occupied.length);
            int width = Math.max(1, cell.getColspan());
            IntStream.range(column, Math.min(column + width, occupied.length))
                .forEach(index -> occupied[index] = number + Math.max(1, cell.getRowspan()) - 1);
            boolean explicitHeader = number == 1 && "header".equals(cell.getStyle());
            cells.add(new GridCell(cell, number, column + 1, header || explicitHeader));
            cursor = column + width;
        }
        return List.copyOf(cells);
    }
}
